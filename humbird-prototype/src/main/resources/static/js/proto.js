/* 蜂鸟生活原型公共 JS：toast 组件 + fetch 封装 + 金额格式化。无任何依赖。 */

/** 统一 toast：未实现的功能统一提示「该功能在后续课程实现」 */
function toast(msg, durationMs) {
  var wrap = document.getElementById('toast-wrap');
  if (!wrap) {
    wrap = document.createElement('div');
    wrap.id = 'toast-wrap';
    document.body.appendChild(wrap);
  }
  var el = document.createElement('div');
  el.className = 'toast';
  el.textContent = msg;
  wrap.appendChild(el);
  setTimeout(function () { wrap.removeChild(el); }, durationMs || 2200);
}

/** 未实现动作统一提示 */
function notImplemented(feature) {
  toast((feature ? feature + '：' : '') + '该功能在后续课程实现');
}

/** 金额（分）→ 展示字符串，如 2700 → "¥27.00" */
function yuan(fen) {
  return '¥' + (fen / 100).toFixed(2).replace(/\.00$/, '');
}

/** 统一接口封装：自动带 X-Auth-Token，401 跳回登录页 */
function api(path, options) {
  options = options || {};
  options.headers = Object.assign({ 'X-Auth-Token': localStorage.getItem('protoToken') || '' },
    options.headers || {});
  return fetch(path, options).then(function (res) {
    if (res.status === 401) {
      localStorage.removeItem('protoToken');
      location.href = 'login.html';
      throw new Error('未登录');
    }
    return res.json();
  }).then(function (r) {
    if (r.code !== 0) throw new Error(r.message || '请求失败');
    return r.data;
  });
}

/** POST/写操作便捷封装：send('/path', {a:1}) → 自动 JSON 序列化 */
function send(path, body) {
  return api(path, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: body === undefined ? '{}' : JSON.stringify(body)
  });
}

function esc(s) {
  return String(s == null ? '' : s).replace(/[<>&"]/g, function (c) {
    return { '<': '&lt;', '>': '&gt;', '&': '&amp;', '"': '&quot;' }[c];
  });
}
