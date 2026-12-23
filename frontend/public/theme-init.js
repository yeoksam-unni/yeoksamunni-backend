// 첫 화면이 깜빡이지 않게 고른 모드를 먼저 적용함 (이후는 src/theme.js)
(function () {
  var saved = null
  try { saved = localStorage.getItem('theme') } catch (e) { /* 저장소를 못 쓰는 브라우저 */ }
  var dark = saved ? saved === 'dark' : matchMedia('(prefers-color-scheme: dark)').matches
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
})()
