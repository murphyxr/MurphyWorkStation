/* Static starfield used by the new-feature design previews (same visual language as settings.html). */
(function () {
  var canvas = document.getElementById('stars');
  if (!canvas) return;
  var rect = canvas.getBoundingClientRect();
  var dpr = window.devicePixelRatio || 1;
  canvas.width = Math.round(rect.width * dpr);
  canvas.height = Math.round(rect.height * dpr);
  var ctx = canvas.getContext('2d');
  ctx.scale(dpr, dpr);
  var seed = 20261217;
  function rand() {
    seed = (seed * 1664525 + 1013904223) % 4294967296;
    return seed / 4294967296;
  }
  for (var i = 0; i < 170; i++) {
    var x = rand() * rect.width;
    var y = rand() * rect.height;
    var r = 0.25 + rand() * 1.05;
    ctx.beginPath();
    ctx.arc(x, y, r, 0, Math.PI * 2);
    ctx.fillStyle = 'rgba(210, 230, 255, ' + (0.12 + rand() * 0.5).toFixed(2) + ')';
    ctx.fill();
  }
})();
