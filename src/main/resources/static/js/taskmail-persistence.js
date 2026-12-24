(() => {
	const api = '/api/workspaces';
	const migrationKey = `taskmail-h2-import-v1-${document.body.dataset.userId||'anonymous'}`;
	let state;
	let storeKey;
	let bootstrapPromise = Promise.resolve();
	let active = false;
	const queues = new Map();
	const metadataTimers = new Map();
	const notify = (ja, en) => window.toast?.(
		document.getElementById('uiLang')?.value === 'en' ? en : ja
	);

	const queue = (workspaceId, action) => {
		const previous = queues.get(workspaceId) || Promise.resolve();
		const next = previous.catch(() => {}).then(action);
		queues.set(workspaceId, next);
		return next.finally(() => {
			if (queues.get(workspaceId) === next) queues.delete(workspaceId);
		});
	};

	const request = async (url, options = {}) => {
		const response = await fetch(url, {
			headers: { 'Content-Type': 'application/json', ...options.headers },
			...options
		});
		if (!response.ok) {
			const detail = await response.text();
			const error=new Error(detail || `HTTP ${response.status}`); error.status=response.status; throw error;
		}
		return response.status === 204 ? null : response.json();
	};

	const workspacePayload = workspace => ({
		name: workspace.name,
		kind: workspace.kind,
		referenceDate: workspace.asOf,
		columns: (workspace.columns || []).map((column, position) => ({
			id: column.id,
			name: column.name,
			type: column.type,
			options: column.options || [],
			required: Boolean(column.required),
			visible: column.visible !== false,
			position
		}))
	});

	const migrationPayload = database => ({
		workspaces: (database.workspaces || []).map(workspace => ({
			id: workspace.id,
			...workspacePayload(workspace),
			tasks: (workspace.tasks || []).map(task => ({ id: task.id, values: task.values || {} }))
		}))
	});

	const saveLocal = () => {
		try {
			localStorage.setItem(storeKey, JSON.stringify(state));
		} catch {
			notify('DBには保存しましたが、ブラウザー内の既存データを更新できませんでした。',
				'The database was updated, but the existing browser data could not be refreshed.');
		}
	};

	const putWorkspace = workspace => request(`${api}/${encodeURIComponent(workspace.id)}`, {
			method: 'PUT',
			body: JSON.stringify(workspacePayload(workspace))
		});

	const putTask = (workspaceId, task) => request(taskUrl(workspaceId, task.id), {
		method: 'PUT', body: JSON.stringify({ values: task.values || {} })
	});

	const syncWorkspaceNow = async workspace => {
		await putWorkspace(workspace);
		for (const task of workspace.tasks || []) await putTask(workspace.id, task);
	};

	const syncWorkspace = workspace => {
		if (!workspace?.id) return Promise.resolve();
		clearTimeout(metadataTimers.get(workspace.id));
		return new Promise(resolve => {
			metadataTimers.set(workspace.id, setTimeout(() => {
				metadataTimers.delete(workspace.id);
				queue(workspace.id, () => syncWorkspaceNow(workspace)).catch(failure).finally(resolve);
			}, 200));
		});
	};

	const taskUrl = (workspaceId, taskId) =>
		`${api}/${encodeURIComponent(workspaceId)}/tasks/${encodeURIComponent(taskId)}`;

	const syncTask = (workspaceId, task) => bootstrapPromise.then(() => queue(workspaceId, async () => {
		const workspace = state?.workspaces.find(item => item.id === workspaceId);
		if (!workspace) throw new Error('ワークスペースが見つかりません。');
		await putWorkspace(workspace);
		await putTask(workspaceId, task);
		const current = state.workspaces.find(item => item.id === workspaceId);
		current.tasks = (current.tasks || []).filter(item => item.id !== task.id).concat([task]);
		saveLocal();
	})).catch(failure);

	const deleteTask = (workspaceId, taskId) => bootstrapPromise.then(() => queue(workspaceId, async () => {
		await request(taskUrl(workspaceId, taskId), { method: 'DELETE' });
		const workspace = state?.workspaces.find(item => item.id === workspaceId);
		if (workspace) {
			workspace.tasks = (workspace.tasks || []).filter(item => item.id !== taskId);
			saveLocal();
		}
	})).catch(failure);

	const syncTasks = workspace => bootstrapPromise.then(() => queue(workspace.id, async () => {
		await putWorkspace(workspace);
		for (const task of workspace.tasks || []) await putTask(workspace.id, task);
	})).catch(failure);

	const deleteColumn = (workspaceId, columnId) => bootstrapPromise.then(() => queue(workspaceId,
		() => request(`${api}/${encodeURIComponent(workspaceId)}/columns/${encodeURIComponent(columnId)}`,
			{ method: 'DELETE' })));

	const deleteWorkspace = workspaceId => bootstrapPromise.then(() => {
		clearTimeout(metadataTimers.get(workspaceId));
		metadataTimers.delete(workspaceId);
		return queue(workspaceId, () => request(`${api}/${encodeURIComponent(workspaceId)}`, { method: 'DELETE' }));
	});

	const bulk = (workspaceId, action, payload) => bootstrapPromise.then(() => queue(workspaceId,
		() => request(`${api}/${encodeURIComponent(workspaceId)}/tasks/${action}`, {
			method: 'POST', body: JSON.stringify(payload)
		})));

	async function start(database, key) {
		state = database;
		storeKey = key;
		bootstrapPromise = (async () => {
			try {
				const demoGuest = document.body.dataset.userRole === 'ROLE_DEMO';
				if (demoGuest) {
					const session = await request('/api/demo/session');
					const owned = await request(api);
					const demo = owned.find(workspace => workspace.id === session.workspaceId);
					if (!demo) throw new Error('The demo workspace was not created for this visitor.');
					const columns = await request(`${api}/${encodeURIComponent(demo.id)}/columns`);
					const tasks = await request(`${api}/${encodeURIComponent(demo.id)}/tasks`);
					const workspace = state.workspaces.find(item => item.id === demo.id) || state.workspaces[0] || {};
					workspace.id = demo.id;
					workspace.name = demo.name;
					workspace.kind = 'trade';
					workspace.asOf = demo.referenceDate;
					workspace.columns = columns.map(column => {
						let options=[];
						try { options=JSON.parse(column.optionsJson || '[]'); } catch {}
						return {id:column.id,name:column.name,type:column.type,options,required:column.required,visible:column.visible};
					});
					workspace.tasks = tasks;
					const phase5 = `${api}/${encodeURIComponent(demo.id)}/phase5`;
					const categories = await request(`${phase5}/categories`);
					const categoryNames = new Map(categories.map(category => [category.id, category.name]));
					const contacts = await request(`${phase5}/contacts`);
					workspace.contacts = contacts.map(contact => ({
						id:contact.id,company:contact.companyName || '',name:contact.contactName || '',email:contact.email || '',
						role:categoryNames.get(contact.categoryId) || '',categoryId:contact.categoryId,favorite:Boolean(contact.favorite),
						language:contact.language || 'ja',country:contact.country || '',image:contact.imageData || ''
					}));
					state.workspaces = [workspace];
					state.active = demo.id;
					saveLocal();
				}
				if (!demoGuest && localStorage.getItem(migrationKey) !== 'complete') {
					await request(`${api}/import`, {
						method: 'POST', body: JSON.stringify(migrationPayload(database))
					});
				}
				if (!demoGuest) {
					for (const workspace of state.workspaces || []) {
						const tasks = await request(`${api}/${encodeURIComponent(workspace.id)}/tasks`);
						workspace.tasks = tasks;
					}
				}
				active = true;
				if (!demoGuest) {
					for (const workspace of state.workspaces || []) {
						await queue(workspace.id, () => syncWorkspaceNow(workspace));
					}
				}
				saveLocal();
				if (!demoGuest) localStorage.setItem(migrationKey, 'complete');
				document.body.dataset.workspaceReady='true';
				notify('ワークスペースとタスクをH2 Databaseと同期しました。',
					'Workspaces and tasks are synchronized with H2 Database.');
			} catch (error) {
				console.error('TaskMail Assist database initialization failed', error);
				if(error.status===401||error.status===403){localStorage.removeItem(storeKey);localStorage.removeItem(migrationKey)}
				const loading=document.getElementById('authLoading');
				if(loading)loading.textContent=error.status===403?'ワークスペースへのアクセスが確認できません。ログインし直してください。':'サーバーに接続できません。データを表示せず保護しています。再読み込みしてください。';
			}
		})();
		return bootstrapPromise;
	}

	window.TaskMailPersistence = {
		start,
		refreshTasks: (workspaceId, tasks) => {
			const workspace = state?.workspaces?.find(item => item.id === workspaceId);
			if (workspace && Array.isArray(tasks)) { workspace.tasks = tasks; saveLocal(); }
		},
		syncWorkspace: workspace => active && syncWorkspace(workspace).catch(failure),
		syncTask: (workspaceId, task) => syncTask(workspaceId, task).catch(failure),
		deleteTask: (workspaceId, taskId) => deleteTask(workspaceId, taskId).catch(failure),
		syncTasks: workspace => syncTasks(workspace).catch(failure),
		deleteColumn,
		deleteWorkspace,
		bulkDelete: (workspaceId, ids) => bulk(workspaceId, 'bulk-delete', { ids }),
		bulkStatus: (workspaceId, ids, statusColumnId, status) =>
			bulk(workspaceId, 'bulk-status', { ids, statusColumnId, status }),
		get ready() { return active; }
	};

	function failure(error) {
		console.error('TaskMail Assist database operation failed', error);
		notify('DBへの保存に失敗しました。ブラウザー内のデータは保持されています。',
			'Database save failed. Your browser data is preserved.');
	}
})();
