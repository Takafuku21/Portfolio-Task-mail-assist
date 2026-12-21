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
    const method=(init.method||(input instanceof Request?input.method:'GET')).toUpperCase();
    const url=input instanceof Request?input.url:String(input);
    if(token&&header&&!['GET','HEAD','OPTIONS','TRACE'].includes(method)&&new URL(url,location.href).origin===location.origin){
      // Creating a Request from FormData assigns a multipart boundary. Reusing that
      // generated header with the original FormData produces a different boundary.
      const headers=new Headers(init.headers||(input instanceof Request?input.headers:undefined));
      headers.set(header,token);
      init={...init,headers};
    }
    return original(input,init);
  };
})();
