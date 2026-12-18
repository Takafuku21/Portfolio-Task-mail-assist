(() => {
  const userId=document.body.dataset.userId||'';
  if(!userId)location.replace('/login');
  const privateStore=`taskmail-custom-prototype-v2-${userId}`;
  if(userId&&document.body.dataset.userRole==='ROLE_ADMIN'&&!localStorage.getItem(privateStore)){
    const legacy=localStorage.getItem('taskmail-custom-prototype-v2');
    if(legacy)localStorage.setItem(privateStore,legacy);
  }
  const token=document.querySelector('meta[name="csrf-token"]')?.content;
  const header=document.querySelector('meta[name="csrf-header"]')?.content;
  const original=window.fetch.bind(window);
  window.fetch=(input,init={})=>{
    const request=new Request(input,init), method=(init.method||request.method||'GET').toUpperCase();
    if(token&&header&&!['GET','HEAD','OPTIONS','TRACE'].includes(method)&&new URL(request.url,location.href).origin===location.origin){
      const headers=new Headers(request.headers); headers.set(header,token);
      init={...init,headers};
    }
    return original(input,init);
  };
})();
