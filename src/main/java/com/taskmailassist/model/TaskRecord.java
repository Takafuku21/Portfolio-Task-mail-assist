package com.taskmailassist.model;

public class TaskRecord {
	private String id;
	private String valuesJson;
	private String searchableText;

	public String getId() {
		return id;
	}

	public void setId(String id) {
		this.id = id;
	}

	public String getValuesJson() {
		return valuesJson;
	}

	public void setValuesJson(String valuesJson) {
		this.valuesJson = valuesJson;
	}

	public String getSearchableText() {
		return searchableText;
	}

	public void setSearchableText(String searchableText) {
		this.searchableText = searchableText;
	}
}
