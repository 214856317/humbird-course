/* 蜂鸟生活 · 前端公共请求封装
 * 统一带 Authorization: Bearer <accessToken>；统一解析 R 信封；
 * 1002（未登录）/ 2003（假凭证）→ 踢回登录页，由后端拦截器做最终裁决。
 */
const API = {
  token() { return localStorage.getItem('accessToken') || ''; },

  async request(method, url, body) {
    const headers = { 'Content-Type': 'application/json' };
    const t = this.token();
    if (t) headers['Authorization'] = 'Bearer ' + t;
    const resp = await fetch(url, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
    const r = await resp.json();
    if (r.code === 1002 || r.code === 2003) { logout(); }
    return r;
  },

  get(url) { return this.request('GET', url); },
  post(url, body) { return this.request('POST', url, body); },
  del(url) { return this.request('DELETE', url); },

  /* multipart 文件上传（1B-02 对象存储）：不让浏览器自己设 Content-Type（要带 boundary） */
  async upload(url, file, biz) {
    const fd = new FormData();
    fd.append('file', file);
    if (biz) fd.append('biz', biz);
    const headers = { 'Authorization': 'Bearer ' + this.token() };
    const resp = await fetch(url, { method: 'POST', headers, body: fd });
    const r = await resp.json();
    if (r.code === 1002 || r.code === 2003) { logout(); }
    return r;
  }
};

/* 拉当前用户身份（username + roles）；失败回登录页 */
async function loadIdentity() {
  const id = JSON.parse(localStorage.getItem('identity') || 'null');
  if (id && id.roles) return id;                       // 有缓存先用，失败再刷
  const r = await API.get('/api/user/identity');
  if (r.code !== 0) { logout(); return null; }
  localStorage.setItem('identity', JSON.stringify(r.data));
  return r.data;
}

/* 页面进入守卫：没有要求的角色 → 直接在页面里亮 1003，不再发请求 */
function requireRoles(allowed) {
  const id = JSON.parse(localStorage.getItem('identity') || 'null');
  if (!id) { location.href = '/index.html'; return null; }
  const ok = allowed.some(code => id.roles.includes(code));
  if (!ok) {
    document.body.innerHTML =
      '<div class="noauth">🚫 code=1003 无权限访问<br>当前角色：' +
      (id.roles.join(', ') || '无') + '<br><a href="/index.html">返回登录/入口</a></div>';
    return null;
  }
  return id;
}

function logout() {
  localStorage.removeItem('accessToken');
  localStorage.removeItem('refreshToken');
  localStorage.removeItem('identity');
  localStorage.removeItem('storeId');
  location.href = '/index.html';
}
