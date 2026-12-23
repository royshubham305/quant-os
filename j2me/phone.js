/* Quant OS — the phone around the Java machine: screen, keys, sound, saved
   games, and adding .jar files to the J2ME app list. */
(function () {
  'use strict';
  var Q = window.Q, J = window.QuantJava;
  if (!Q || !Q.midp || !J) return;
  var M = Q.midp, natives = J.natives, Later = J.Later;
  var S1 = 'Ljava/lang/String;', I1 = 'Ljavax/microedition/lcdui/Image;', F1 = 'Ljavax/microedition/lcdui/Font;';
  /* The same numbers as in Display.java */
  var CLOSE = 0, KEY_DOWN = 1, KEY_UP = 2, KEY_REPEAT = 3, POINTER_DOWN = 4, POINTER_MOVE = 5, POINTER_UP = 6, COMMAND = 8, ITEM = 10;

  /* ---------------- pictures ---------------- */
  function surface(w, h) {
    var c = document.createElement('canvas');
    c.width = w;
    c.height = h;
    /* Small pictures that games often read back: keep them off the GPU. */
    var ctx = c.ctx = c.getContext('2d', { willReadFrequently: true });
    ctx.imageSmoothingEnabled = false;
    ctx.save();
    return c;
  }
  function sized(vm, o, c) {
    o.x = c;
    vm.set(o, 'width', c.width);
    vm.set(o, 'height', c.height);
  }
  function area(vm, w, h) { if (w * h > 16 << 20) vm.fail('java/lang/OutOfMemoryError', 'picture of ' + w + ' x ' + h); }

  /* Picture data for w x h ARGB ints. scan may be negative. */
  function argb(vm, a, off, scan, w, h, alpha) {
    var last = off + (h - 1) * scan;
    if (Math.min(off, last) < 0 || Math.max(off, last) + w > a.length) vm.fail('java/lang/ArrayIndexOutOfBoundsException');
    var d = new ImageData(w, h), p = d.data, i = 0;
    for (var y = 0; y < h; y++) {
      for (var x = 0, k = off + y * scan; x < w; x++, k++, i += 4) {
        var v = a[k];
        p[i] = v >> 16 & 255;      /* this array clamps, it does not wrap */
        p[i + 1] = v >> 8 & 255;
        p[i + 2] = v & 255;
        p[i + 3] = alpha ? v >>> 24 : 255;
      }
    }
    var c = surface(w, h);
    c.ctx.putImageData(d, 0, 0);
    return c;
  }

  /* X = a*x + c*y + e, Y = b*x + d*y + f, for Sprite's eight transforms */
  function matrix(t, w, h) {
    switch (t) {
      case 1: return [1, 0, 0, -1, 0, h];
      case 2: return [-1, 0, 0, 1, w, 0];
      case 3: return [-1, 0, 0, -1, w, h];
      case 4: return [0, 1, 1, 0, 0, 0];
      case 5: return [0, 1, -1, 0, h, 0];
      case 6: return [0, -1, 1, 0, 0, w];
      case 7: return [0, -1, -1, 0, h, w];
      default: return [1, 0, 0, 1, 0, 0];
    }
  }
  function blit(ctx, from, sx, sy, w, h, t, x, y) {
    if (!t) { ctx.drawImage(from, sx, sy, w, h, x, y, w, h); return; }
    var m = matrix(t, w, h);
    ctx.setTransform(m[0], m[1], m[2], m[3], m[4] + x, m[5] + y);
    ctx.drawImage(from, sx, sy, w, h, 0, 0, w, h);
    ctx.setTransform(1, 0, 0, 1, 0, 0);
  }

  natives('javax/microedition/lcdui/Image', {
    'blank(IIZ)V': function (o, w, h, white) {
      area(this, w, h);
      var c = surface(w, h);
      if (white) { c.ctx.fillStyle = '#fff'; c.ctx.fillRect(0, 0, w, h); }
      sized(this, o, c);
    },
    'decode([BII)Z': function (o, b, off, n) {
      var vm = this, bytes = new Uint8Array(b.a.buffer, b.a.byteOffset + off, n).slice();
      return new Later(createImageBitmap(new Blob([bytes], { type: bytes[0] === 0xff ? 'image/jpeg' : bytes[0] === 0x47 ? 'image/gif' : 'image/png' })).then(function (bmp) {
        if (bmp.width * bmp.height > 16 << 20) return false;
        var c = surface(bmp.width, bmp.height);
        c.ctx.drawImage(bmp, 0, 0);
        sized(vm, o, c);
        return true;
      }, function () { return false; }));
    },
    'pixels([IIIZ)V': function (o, a, w, h, alpha) { area(this, w, h); sized(this, o, argb(this, a.a, 0, w, w, h, alpha)); },
    ['part(' + I1 + 'IIIII)V']: function (o, from, x, y, w, h, t) {
      var c = t >= 4 ? surface(h, w) : surface(w, h);
      blit(c.ctx, from.x, x, y, w, h, t, 0, 0);
      sized(this, o, c);
    },
    'getRGB([IIIIIII)V': function (o, a, off, scan, x, y, w, h) {
      if (w <= 0 || h <= 0) return;
      if (!a) this.npe();
      if (x < 0 || y < 0 || x + w > o.x.width || y + h > o.x.height) this.fail('java/lang/IllegalArgumentException');
      var last = off + (h - 1) * scan;
      if (Math.min(off, last) < 0 || Math.max(off, last) + w > a.a.length) this.fail('java/lang/ArrayIndexOutOfBoundsException');
      var p = o.x.ctx.getImageData(x, y, w, h).data, i = 0;
      for (var r = 0; r < h; r++) for (var c = 0, k = off + r * scan; c < w; c++, k++, i += 4) a.a[k] = p[i + 3] << 24 | p[i] << 16 | p[i + 1] << 8 | p[i + 2];
    }
  });

  /* ---------------- fonts ---------------- */
  var measure = document.createElement('canvas').getContext('2d'), widths = new Map();
  function fontCss(vm, f) {
    var style = vm.get(f, 'style'), size = vm.get(f, 'size');
    return (style & 2 ? 'italic ' : '') + (style & 1 ? 'bold ' : '') + (size === 8 ? 11 : size === 16 ? 16 : 13) + 'px ' +
      (vm.get(f, 'face') === 32 ? 'monospace' : 'sans-serif');
  }
  function textWidth(css, s) {
    var key = css + '|' + s, w = widths.get(key);
    if (w === undefined) {
      measure.font = css;
      w = Math.ceil(measure.measureText(s).width);
      if (widths.size > 4000) widths.clear();
      widths.set(key, w);
    }
    return w;
  }
  natives('javax/microedition/lcdui/Font', { ['width(' + S1 + ')I']: function (f, s) { return textWidth(fontCss(this, f), s.s); } });

  /* ---------------- drawing ----------------
     Several Graphics can share one picture, each with its own colour and clip.
     pen() makes this one's settings current before it draws. */
  function pen(o) {
    var g = o.x, ctx = g.c.ctx;
    if (g.c.pen !== g) {
      ctx.restore();
      ctx.save();
      if (g.x > 0 || g.y > 0 || g.x + g.w < g.c.width || g.y + g.h < g.c.height) {
        ctx.beginPath();
        ctx.rect(g.x, g.y, Math.max(0, g.w), Math.max(0, g.h));
        ctx.clip();
      }
      ctx.fillStyle = ctx.strokeStyle = g.css;
      ctx.lineWidth = 1;
      g.c.pen = g;
    }
    return ctx;
  }
  function changed(g) { if (g.c.pen === g) g.c.pen = null; }
  function colour(g, v, a) {
    g.rgb = v & 0xffffff;
    g.css = a === 255 ? '#' + ('00000' + g.rgb.toString(16)).slice(-6) : 'rgba(' + (v >> 16 & 255) + ',' + (v >> 8 & 255) + ',' + (v & 255) + ',' + a / 255 + ')';
    if (g.c.pen === g) g.c.ctx.fillStyle = g.c.ctx.strokeStyle = g.css;
  }
  function line(ctx, x1, y1, x2, y2, dotted) {
    if (!dotted && (x1 === x2 || y1 === y2)) {
      ctx.fillRect(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1) + 1, Math.abs(y2 - y1) + 1);
      return;
    }
    var dx = Math.abs(x2 - x1), dy = Math.abs(y2 - y1), sx = x1 < x2 ? 1 : -1, sy = y1 < y2 ? 1 : -1, e = dx - dy;
    /* a line far outside the picture must not take forever */
    for (var n = Math.min(Math.max(dx, dy), 8192), i = 0; i <= n; i++) {
      if (!dotted || i % 4 < 2) ctx.fillRect(x1, y1, 1, 1);
      var e2 = 2 * e;
      if (e2 > -dy) { e -= dy; x1 += sx; }
      if (e2 < dx) { e += dx; y1 += sy; }
    }
  }
  function arc(ctx, x, y, w, h, s, a, fill) {
    if (w < 0 || h < 0) return;
    var cx = x + w / 2, cy = y + h / 2, whole = Math.abs(a) >= 360;
    ctx.beginPath();
    if (fill && !whole) ctx.moveTo(cx, cy);
    ctx.ellipse(cx, cy, w / 2, h / 2, 0, -s * Math.PI / 180, whole ? -s * Math.PI / 180 + 2 * Math.PI : -(s + a) * Math.PI / 180, !whole && a > 0);
    if (fill) ctx.fill(); else ctx.stroke();
  }
  function round(ctx, x, y, w, h, aw, ah) {
    var rx = Math.min(aw, w) / 2, ry = Math.min(ah, h) / 2, P = Math.PI;
    ctx.beginPath();
    ctx.ellipse(x + rx, y + ry, rx, ry, 0, P, 1.5 * P);
    ctx.ellipse(x + w - rx, y + ry, rx, ry, 0, 1.5 * P, 2 * P);
    ctx.ellipse(x + w - rx, y + h - ry, rx, ry, 0, 0, 0.5 * P);
    ctx.ellipse(x + rx, y + h - ry, rx, ry, 0, 0.5 * P, P);
    ctx.closePath();
  }
  function polygon(ctx, xs, ys, fill) {
    ctx.beginPath();
    for (var i = 0; i < xs.length; i++) ctx.lineTo(xs[i], ys[i]);
    ctx.closePath();
    if (fill) ctx.fill();
    /* The edge belongs to the shape on a phone. */
    ctx.stroke();
  }

  natives('javax/microedition/lcdui/Graphics', {
    ['open(' + I1 + ')V']: function (o, i) {
      var c = i.x;
      o.x = { c: c, tx: 0, ty: 0, x: 0, y: 0, w: c.width, h: c.height, rgb: 0, css: '#000000', dots: false };
    },
    'translate(II)V': function (o, x, y) { o.x.tx += x; o.x.ty += y; },
    'getTranslateX()I': function (o) { return o.x.tx; },
    'getTranslateY()I': function (o) { return o.x.ty; },
    'setColor(I)V': function (o, v) { colour(o.x, v, 255); },
    '$argb(I)V': function (o, v) { colour(o.x, v, v >>> 24); },
    'getColor()I': function (o) { return o.x.rgb; },
    'dots(Z)V': function (o, on) { o.x.dots = !!on; },
    'setClip(IIII)V': function (o, x, y, w, h) {
      var g = o.x;
      g.x = x + g.tx; g.y = y + g.ty; g.w = Math.max(0, w); g.h = Math.max(0, h);
      changed(g);
    },
    'clipRect(IIII)V': function (o, x, y, w, h) {
      var g = o.x, r = Math.min(g.x + g.w, x + g.tx + w), b = Math.min(g.y + g.h, y + g.ty + h);
      g.x = Math.max(g.x, x + g.tx); g.y = Math.max(g.y, y + g.ty);
      g.w = Math.max(0, r - g.x); g.h = Math.max(0, b - g.y);
      changed(g);
    },
    'getClipX()I': function (o) { return o.x.x - o.x.tx; },
    'getClipY()I': function (o) { return o.x.y - o.x.ty; },
    'getClipWidth()I': function (o) { return o.x.w; },
    'getClipHeight()I': function (o) { return o.x.h; },
    'drawLine(IIII)V': function (o, x1, y1, x2, y2) { var g = o.x; line(pen(o), x1 + g.tx, y1 + g.ty, x2 + g.tx, y2 + g.ty, g.dots); },
    'fillRect(IIII)V': function (o, x, y, w, h) { if (w > 0 && h > 0) pen(o).fillRect(x + o.x.tx, y + o.x.ty, w, h); },
    'drawRect(IIII)V': function (o, x, y, w, h) {
      if (w < 0 || h < 0) return;
      var g = o.x, c = pen(o);
      x += g.tx; y += g.ty;
      line(c, x, y, x + w, y, g.dots);
      if (h) line(c, x, y + h, x + w, y + h, g.dots);
      if (h > 1) { line(c, x, y + 1, x, y + h - 1, g.dots); if (w) line(c, x + w, y + 1, x + w, y + h - 1, g.dots); }
    },
    'drawRoundRect(IIIIII)V': function (o, x, y, w, h, aw, ah) { if (w < 0 || h < 0) return; var c = pen(o); round(c, x + o.x.tx + 0.5, y + o.x.ty + 0.5, w, h, Math.abs(aw), Math.abs(ah)); c.stroke(); },
    'fillRoundRect(IIIIII)V': function (o, x, y, w, h, aw, ah) { if (w <= 0 || h <= 0) return; var c = pen(o); round(c, x + o.x.tx, y + o.x.ty, w, h, Math.abs(aw), Math.abs(ah)); c.fill(); },
    'drawArc(IIIIII)V': function (o, x, y, w, h, s, a) { arc(pen(o), x + o.x.tx + 0.5, y + o.x.ty + 0.5, w, h, s, a, false); },
    'fillArc(IIIIII)V': function (o, x, y, w, h, s, a) { arc(pen(o), x + o.x.tx, y + o.x.ty, w, h, s, a, true); },
    'fillTriangle(IIIIII)V': function (o, x1, y1, x2, y2, x3, y3) {
      var x = o.x.tx + 0.5, y = o.x.ty + 0.5;
      polygon(pen(o), [x1 + x, x2 + x, x3 + x], [y1 + y, y2 + y, y3 + y], true);
    },
    '$polygon([II[IIIZ)V': function (o, xs, xAt, ys, yAt, n, fill) {
      if (!xs || !ys) this.npe();
      if (xAt < 0 || yAt < 0 || xAt + n > xs.a.length || yAt + n > ys.a.length) this.fail('java/lang/ArrayIndexOutOfBoundsException');
      var X = [], Y = [];
      for (var i = 0; i < n; i++) { X.push(xs.a[xAt + i] + o.x.tx + 0.5); Y.push(ys.a[yAt + i] + o.x.ty + 0.5); }
      if (n > 1) polygon(pen(o), X, Y, fill);
    },
    ['text(' + S1 + 'III' + F1 + 'II)V']: function (o, s, x, y, anchor, f, height, base) {
      var c = pen(o), css = fontCss(this, f), w = 0, under = this.get(f, 'style') & 4;
      if (anchor & 9 || under) w = textWidth(css, s.s);
      x += o.x.tx - (anchor & 1 ? w >> 1 : anchor & 8 ? w : 0);
      y += o.x.ty + (anchor & 64 ? 0 : anchor & 32 ? base - height : base);
      c.font = css;
      c.fillText(s.s, x, y);
      if (under) c.fillRect(x, y + 1, w, 1);
    },
    ['drawRegion(' + I1 + 'IIIIIIII)V']: function (o, i, sx, sy, w, h, t, x, y, anchor) {
      if (!i) this.npe();
      if (w <= 0 || h <= 0) return;
      if (t < 0 || t > 7 || sx < 0 || sy < 0 || sx + w > i.x.width || sy + h > i.x.height) this.fail('java/lang/IllegalArgumentException');
      var tw = t >= 4 ? h : w, th = t >= 4 ? w : h;
      x += o.x.tx - (anchor & 1 ? tw >> 1 : anchor & 8 ? tw : 0);
      y += o.x.ty - (anchor & 2 ? th >> 1 : anchor & 32 ? th : 0);
      blit(pen(o), i.x, sx, sy, w, h, t, x, y);
    },
    'copyArea(IIIIIII)V': function (o, sx, sy, w, h, x, y, anchor) {
      if (w <= 0 || h <= 0) return;
      var g = o.x;
      x += g.tx - (anchor & 1 ? w >> 1 : anchor & 8 ? w : 0);
      y += g.ty - (anchor & 2 ? h >> 1 : anchor & 32 ? h : 0);
      pen(o).drawImage(g.c, sx + g.tx, sy + g.ty, w, h, x, y, w, h);
    },
    'drawRGB([IIIIIIIZ)V': function (o, a, off, scan, x, y, w, h, alpha) {
      if (!a) this.npe();
      if (w <= 0 || h <= 0) return;
      area(this, w, h);
      var c = argb(this, a.a, off, scan, w, h, alpha);
      pen(o).drawImage(c, x + o.x.tx, y + o.x.ty);
    }
  });

  /* ---------------- sound ---------------- */
  var audio = null;
  function speaker() {
    if (!audio) { var A = window.AudioContext || window.webkitAudioContext; if (A) audio = new A(); }
    if (audio && audio.state === 'suspended') audio.resume().catch(function () {});
    return audio;
  }
  function hertz(note) { return 440 * Math.pow(2, (note - 69) / 12); }

  var noise = null;
  function voice(a, out, n, at) {
    var g = a.createGain(), src, len = Math.max(0.04, Math.min(n.len, 8));
    if (n.drum) {
      if (!noise) { noise = a.createBuffer(1, a.sampleRate / 4, a.sampleRate); var d = noise.getChannelData(0); for (var i = 0; i < d.length; i++) d[i] = Math.random() * 2 - 1; }
      src = a.createBufferSource();
      src.buffer = noise;
      len = n.note < 41 ? 0.12 : 0.05;
    } else {
      src = a.createOscillator();
      src.type = n.kind;
      src.frequency.value = hertz(n.note);
    }
    var v = Math.max(0.0002, n.vol * 0.16);
    g.gain.setValueAtTime(v, at);
    g.gain.exponentialRampToValueAtTime(Math.max(0.0001, v * 0.35), at + len);
    g.gain.linearRampToValueAtTime(0, at + len + 0.03);
    src.connect(g);
    g.connect(out);
    src.start(at);
    src.stop(at + len + 0.04);
  }

  /* A MIDI file as a list of notes, in seconds. */
  function midi(b) {
    var v = new DataView(b.buffer, b.byteOffset, b.byteLength), p = 8 + v.getUint32(4), div = v.getUint16(12), events = [], order = 0;
    if (div & 0x8000) div = 480;
    while (p + 8 <= b.length) {
      var id = v.getUint32(p), end = Math.min(b.length, p + 8 + v.getUint32(p + 4)), tick = 0, status = 0;
      p += 8;
      if (id !== 0x4d54726b) { p = end; continue; }
      var num = function () { var n = 0, c; do { c = b[p++]; n = n << 7 | c & 127; } while (c & 128 && p < end); return n; };
      while (p < end) {
        tick += num();
        if (b[p] & 128) status = b[p++];
        if (status === 0xff) {
          var type = b[p++], n = num();
          if (type === 0x51) events.push([tick, order++, 'T', b[p] << 16 | b[p + 1] << 8 | b[p + 2]]);
          p += n;
        } else if (status === 0xf0 || status === 0xf7) { p += num(); }
        else {
          var k = status >> 4, x = b[p++], y = k === 12 || k === 13 ? 0 : b[p++];
          events.push([tick, order++, k, status & 15, x, y]);
        }
      }
      p = end;
    }
    events.sort(function (a, b) { return a[0] - b[0] || a[1] - b[1]; });
    var beat = 0.5, time = 0, last = 0, prog = [], vol = [], on = {}, notes = [];
    events.forEach(function (e) {
      time += (e[0] - last) / div * beat;
      last = e[0];
      if (e[2] === 'T') { beat = e[3] / 1e6; return; }
      var ch = e[3], key = ch * 128 + e[4];
      if (e[2] === 9 && e[5] > 0) {
        var pr = prog[ch] || 0;
        var n = { at: time, len: 0.1, note: e[4], vol: e[5] / 127 * (vol[ch] === undefined ? 0.8 : vol[ch]), drum: ch === 9,
          kind: pr >= 80 && pr < 88 || pr >= 56 && pr < 64 ? 'square' : pr >= 40 && pr < 56 || pr >= 24 && pr < 32 ? 'sawtooth' : 'triangle' };
        on[key] = n;
        notes.push(n);
      } else if (e[2] === 8 || e[2] === 9) { if (on[key]) { on[key].len = time - on[key].at; delete on[key]; } }
      else if (e[2] === 12) prog[ch] = e[4];
      else if (e[2] === 11 && e[4] === 7) vol[ch] = e[5] / 127;
    });
    return { notes: notes, len: time };
  }

  /* javax.microedition.media.control.ToneControl's sequences */
  function tones(b) {
    var tempo = 120, res = 64, vol = 1, time = 0, notes = [], blocks = {}, i = 0, budget = 5000;
    function run(from, to) {
      for (var i = from; i + 1 < to && budget-- > 0; i += 2) {
        var a = b[i] << 24 >> 24, v = b[i + 1], times = 1;
        if (a === -8) { vol = v / 100; continue; }
        if (a === -7) { if (blocks[v]) run(blocks[v][0], blocks[v][1]); continue; }
        if (a === -9) { times = v; i += 2; a = b[i] << 24 >> 24; v = b[i + 1]; }
        if (a < -1) continue;
        while (times-- > 0) {
          var len = v * 240 / (res * tempo);
          if (a >= 0) notes.push({ at: time, len: len, note: a, vol: vol, kind: 'square' });
          time += len;
        }
      }
    }
    for (; i + 1 < b.length; i += 2) {
      var a = b[i] << 24 >> 24;
      if (a === -3) tempo = b[i + 1] * 4 || 120;
      else if (a === -4) res = b[i + 1] || 64;
      else if (a === -5) {
        var id = b[i + 1], start = i + 2;
        for (i += 2; i + 1 < b.length && b[i] << 24 >> 24 !== -6;) i += 2;
        blocks[id] = [start, i];
      } else if (a !== -2) break;
    }
    run(i, b.length);
    return { notes: notes, len: time };
  }

  function Playing(host, data, type, loops, level) {
    var self = this, a = speaker();
    this.over = false;
    this.done = new Promise(function (r) { self.finish = function (whole) { if (self.over) return; self.over = true; host.sounds.delete(self); clearInterval(self.timer); if (self.src) try { self.src.stop(); } catch (e) {} if (self.out) self.out.disconnect(); r(whole); }; });
    host.sounds.add(this);
    if (!a || !data.length) { setTimeout(this.finish, 50, true); return; }
    this.out = a.createGain();
    this.out.connect(a.destination);
    this.volume(level);
    var song = null;
    try {
      if (data[0] === 0x4d && data[1] === 0x54) song = midi(data);
      else if (type === 'audio/x-tone-seq' || data[0] === 0xfe) song = tones(data);
    } catch (e) { song = { notes: [], len: 0 }; }
    if (song) {
      if (!song.notes.length) { setTimeout(this.finish, 50, true); return; }
      var start = a.currentTime + 0.05, i = 0, left = loops < 0 ? Infinity : loops, len = Math.max(song.len, 0.1);
      var step = function () {
        var until = a.currentTime + 0.5;
        while (left > 0) {
          if (i === song.notes.length) { if (start + len > until) return; start += len; i = 0; left--; continue; }
          var n = song.notes[i];
          if (start + n.at > until) return;
          i++;
          if (start + n.at > a.currentTime - 0.1) voice(a, self.out, n, Math.max(a.currentTime, start + n.at));
        }
        if (a.currentTime >= start) self.finish(true);
      };
      this.timer = setInterval(step, 150);
      step();
      return;
    }
    a.decodeAudioData(data.slice().buffer, function (buf) {
      if (self.over) return;
      var src = self.src = a.createBufferSource(), played = 1;
      src.buffer = buf;
      src.loop = loops < 0;
      src.connect(self.out);
      src.onended = function again() {
        if (self.over) return;
        if (loops > 0 && played++ < loops) { src = self.src = a.createBufferSource(); src.buffer = buf; src.connect(self.out); src.onended = again; src.start(); }
        else self.finish(true);
      };
      src.start();
    }, function () { self.finish(true); });    /* AMR and the like stay silent */
  }
  Playing.prototype.volume = function (level) { if (this.out) this.out.gain.value = level / 100; };

  function tone(host, note, ms, volume) {
    var a = speaker();
    if (a) voice(a, a.destination, { note: note, len: ms / 1000, vol: volume / 100, kind: 'square' }, a.currentTime);
  }
  natives('javax/microedition/media/Sound', {
    'play([BII)V': function (o, b, loops, level) {
      var t = this.get(o, 'type');
      o.x = new Playing(this.host, new Uint8Array(b.a.buffer, b.a.byteOffset, b.a.length).slice(), t ? t.s : '', loops, level);
    },
    'finished()Z': function (o) { return o.x ? new Later(o.x.done) : false; },
    'halt()V': function (o) { if (o.x) o.x.finish(false); },
    'volume(I)V': function (o, level) { if (o.x) o.x.volume(level); }
  });
  natives('javax/microedition/media/Manager', {
    'playTone(III)V': function (note, ms, volume) {
      if (note < 0 || note > 127 || ms <= 0) this.fail('java/lang/IllegalArgumentException');
      tone(this.host, note, Math.min(ms, 5000), Math.max(0, Math.min(100, volume)));
    }
  });
  natives('com/nokia/mid/sound/Sound', { 'note(I)I': function (f) { return Math.max(0, Math.min(127, Math.round(69 + 12 * Math.log2(f / 440)))); } });

  /* ---------------- saved games ----------------
     Q.store 'rms.jar.<jar>.<name>': the same shape the built-in apps use. */
  function records(host, name, create) {
    var all = host.rms, key = 'rms.jar.' + host.def.jar + '.' + name;
    if (!(name in all)) all[name] = Q.store.get(key, null);
    if (!all[name] && create) all[name] = { ids: [], records: [], next: 1, version: 0, at: Date.now() };
    return all[name];
  }
  function save(host, name) { return Q.store.set('rms.jar.' + host.def.jar + '.' + name, host.rms[name]); }
  natives('javax/microedition/rms/RecordStore', {
    ['exists(' + S1 + ')Z']: function (n) { return !!records(this.host, n.s); },
    ['create(' + S1 + ')V']: function (n) { records(this.host, n.s, true); save(this.host, n.s); },
    ['drop(' + S1 + ')V']: function (n) { this.host.rms[n.s] = null; Q.store.del('rms.jar.' + this.host.def.jar + '.' + n.s); },
    ['names()[' + S1]: function () {
      var p = 'rms.jar.' + this.host.def.jar + '.', vm = this;
      return this.wrap('[' + S1, Q.store.keys().filter(function (k) { return k.indexOf(p) === 0; }).map(function (k) { return vm.str(k.slice(p.length)); }));
    },
    ['ids(' + S1 + ')[I']: function (n) { return this.wrap('[I', Int32Array.from(records(this.host, n.s, true).ids)); },
    ['nextId(' + S1 + ')I']: function (n) { return records(this.host, n.s, true).next; },
    ['version(' + S1 + ')I']: function (n) { return records(this.host, n.s, true).version; },
    ['modified(' + S1 + ')J']: function (n) { return BigInt(records(this.host, n.s, true).at); },
    ['read(' + S1 + 'I)[B']: function (n, id) {
      var r = records(this.host, n.s, true), i = r.ids.indexOf(id);
      if (i < 0) return null;
      var s = atob(r.records[i]), a = new Int8Array(s.length);
      for (i = 0; i < a.length; i++) a[i] = s.charCodeAt(i);
      return this.wrap('[B', a);
    },
    ['write(' + S1 + 'I[BII)Z']: function (n, id, b, off, len) {
      var r = records(this.host, n.s, true), old = JSON.stringify(r), i = r.ids.indexOf(id);
      if (!b) { r.ids.splice(i, 1); r.records.splice(i, 1); }
      else {
        if (off < 0 || len < 0 || off + len > b.a.length) this.fail('java/lang/ArrayIndexOutOfBoundsException');
        var u = new Uint8Array(b.a.buffer, b.a.byteOffset + off, len), s = '';
        for (var k = 0; k < len; k += 8192) s += String.fromCharCode.apply(null, u.subarray(k, Math.min(len, k + 8192)));
        if (i < 0) { i = r.ids.length; r.ids.push(id); r.next = Math.max(r.next, id + 1); }
        r.records[i] = btoa(s);
      }
      r.version++;
      r.at = Date.now();
      if (save(this.host, n.s)) return true;
      /* full: keep what was saved before */
      this.host.rms[n.s] = JSON.parse(old);
      return false;
    }
  });

  /* ---------------- events and screens ---------------- */
  natives('quant/Main', {
    'next()I': function () {
      var h = this.host;
      function take() { h.event = h.queue.shift(); return h.event[0]; }
      return h.queue.length ? take() : new Later(new Promise(function (r) { h.awake = function () { h.awake = null; r(take()); }; }));
    },
    'arg(I)I': function (i) { return this.host.event[1 + i] | 0; },
    ['text()' + S1]: function () { return this.str(this.host.event[3] || ''); },
    'post(I)V': function (type) { this.host.post(type); },
    'exit()V': function () { this.host.quit(); },
    ['failed(' + S1 + ')V']: function (s) { this.host.failed(s.s); }
  });

  function el(tag, cls, text) {
    var e = document.createElement(tag);
    if (cls) e.className = cls;
    if (text != null) e.textContent = text;      /* never as HTML: it comes from the jar */
    return e;
  }
  function str(s) { return s ? s.s : null; }
  function picture(i) { var c = el('canvas'); c.width = i.x.width; c.height = i.x.height; c.getContext('2d').drawImage(i.x, 0, 0); return c; }
  function item(host, id, label) {
    var d = el('div', 'j2ui-item');
    if (label) d.appendChild(el('label', '', label.s));
    host.draft.appendChild(d);
    return d;
  }

  natives('quant/Ui', {
    'width()I': function () { return this.host.def.w; },
    'height()I': function () { return this.host.def.h; },
    'keyStates()I': function () { var h = this.host, v = h.keys | h.latch; h.latch = 0; return v; },
    'vibrate(I)Z': function (ms) { if (!navigator.vibrate || !Q.settings.get('haptics')) return false; try { return navigator.vibrate(Math.max(0, Math.min(ms, 1000))); } catch (e) { return false; } },
    'beep(I)V': function (type) { tone(this.host, type === 3 ? 50 : type === 4 ? 84 : 76, 120, 60); },
    ['property(' + S1 + ')' + S1]: function (n) { if (!n) this.npe(); var p = this.host.props; return Object.prototype.hasOwnProperty.call(p, n.s) ? this.str(p[n.s]) : null; },
    ['present(' + I1 + ')V']: function (i) { if (this.host.kind === 0) this.host.ctx.drawImage(i.x, 0, 0); },
    ['begin(I' + S1 + S1 + ')V']: function (kind, title, ticker) {
      var h = this.host, f = this.current.frames;
      h.kind = kind;
      h.draft = el('div', 'j2ui-body');
      h.heading = [str(title), str(ticker)];
      /* Touches go to a game that listens for them; others get swipe steering. */
      if (kind === 0) h.pointer = this.findMethod(f[f.length - 1].L[0].c, 'pointerPressed(II)V').c.name !== 'javax/microedition/lcdui/Canvas';
    },
    'end()V': function () { this.host.showScreen(); },
    ['commands([' + S1 + '[I[I)V']: function (labels, types, priorities) {
      this.host.setCommands(labels.a.map(function (l, i) { return { i: i, label: l.s, type: types.a[i], priority: priorities.a[i] }; }));
    },
    ['text(I' + S1 + S1 + 'IZ)V']: function (id, label, text, look, action) {
      var h = this.host, d = item(h, id, label);
      if (!action) { d.appendChild(document.createTextNode(str(text) || '')); return; }
      var b = el('button', look === 2 ? 'j2ui-row' : 'j2ui-act', str(text) || str(label));
      b.type = 'button';
      b.onclick = function () { h.post(ITEM, id, -1); };
      d.appendChild(b);
    },
    ['image(I' + S1 + I1 + S1 + 'Z)V']: function (id, label, image, alt, action) {
      var h = this.host, d = item(h, id, label);
      if (!image) { d.appendChild(document.createTextNode(str(alt) || '')); return; }
      var c = picture(image);
      if (action) c.onclick = function () { h.post(ITEM, id, -1); };
      d.appendChild(c);
    },
    ['field(I' + S1 + S1 + 'II)V']: function (id, label, text, max, how) {
      var h = this.host, d = item(h, id, label), box = h.kind === 4 && !(how & 0x10000);
      var e = el(box ? 'textarea' : 'input'), type = how & 0xffff;
      if (box) d.style.height = '100%';
      if (!box) e.type = how & 0x10000 ? 'password' : 'text';
      e.inputMode = type === 2 ? 'numeric' : type === 5 ? 'decimal' : type === 3 ? 'tel' : type === 1 ? 'email' : type === 4 ? 'url' : 'text';
      e.autocomplete = 'off';
      e.maxLength = max;
      e.readOnly = !!(how & 0x20000);
      e.value = str(text) || '';
      e.setAttribute('aria-label', str(label) || h.heading[0] || 'text');
      e.oninput = function () {
        var v = e.value;
        if (type === 2) v = v.replace(/(?!^-)[^0-9]/g, '');
        if (type === 5) v = v.replace(/(?!^-)[^0-9.]/g, '');
        if (v !== e.value) e.value = v;
        h.post(ITEM, id, 0, v);
      };
      d.appendChild(e);
    },
    ['choice(I' + S1 + 'I[' + S1 + '[' + I1 + '[Z)V']: function (id, label, type, texts, images, on) {
      var h = this.host, list = h.kind === 2, d = list ? h.draft : item(h, id, label), rows = [];
      function pick(i, open) {
        var v = type === 2 ? !on.a[i] : true;
        if (type !== 2) on.a.fill(0);
        on.a[i] = v ? 1 : 0;
        paint();
        h.post(ITEM, list ? open ? 1 : 0 : id, i * 2 + (v ? 1 : 0));
      }
      if (type === 4) {
        var s = el('select');
        texts.a.forEach(function (t, i) { var o = el('option', '', t.s); o.selected = !!on.a[i]; s.appendChild(o); });
        s.onchange = function () { pick(s.selectedIndex); };
        d.appendChild(s);
        return;
      }
      function paint() {
        rows.forEach(function (r, i) {
          if (r.mark) r.mark.textContent = type === 2 ? on.a[i] ? '☑' : '☐' : on.a[i] ? '◉' : '○';
          r.classList.toggle('sel', list && h.row === i);
        });
      }
      texts.a.forEach(function (t, i) {
        var r = el('button', 'j2ui-row');
        r.type = 'button';
        if (type !== 3) r.appendChild(r.mark = el('span'));
        if (images.a[i]) r.appendChild(picture(images.a[i]));
        r.appendChild(el('span', '', t.s));
        r.onclick = function () { if (list) h.row = i; pick(i, true); };
        rows.push(r);
        d.appendChild(r);
      });
      if (list) {
        h.row = Math.max(0, type === 3 ? on.a.indexOf(1) : Math.min(h.row, texts.a.length - 1));
        h.move = function (by) {
          if (!rows.length) return;
          h.row = (h.row + by + rows.length) % rows.length;
          rows[h.row].scrollIntoView({ block: 'nearest' });
          if (type === 3) pick(h.row, false); else paint();
        };
        h.open = function () { if (rows.length) pick(h.row, true); };
      }
      paint();
    },
    ['gauge(I' + S1 + 'ZII)V']: function (id, label, interactive, max, value) {
      var h = this.host, d = item(h, id, label);
      if (interactive) {
        var r = el('input');
        r.type = 'range';
        r.max = max;
        r.value = value;
        r.oninput = function () { h.post(ITEM, id, +r.value); };
        d.appendChild(r);
      } else {
        var p = el('progress');
        p.style.width = '100%';
        if (max > 0) { p.max = max; p.value = value; }
        d.appendChild(p);
      }
    },
    ['date(I' + S1 + 'I' + S1 + ')V']: function (id, label, mode, value) {
      var h = this.host, d = item(h, id, label), e = el('input');
      e.type = mode === 1 ? 'date' : mode === 2 ? 'time' : 'datetime-local';
      e.value = value.s;
      e.onchange = function () { h.post(ITEM, id, 0, e.value); };
      d.appendChild(e);
    }
  });

  /* ---------------- the phone ---------------- */
  var ACTION = { '-1': 1, 50: 1, '-2': 6, 56: 6, '-3': 2, 52: 2, '-4': 5, 54: 5, '-5': 8, 53: 8, 55: 9, 57: 10, 42: 11, 35: 12 };

  function JarHost(container, def, win) {
    var self = this;
    this.queue = [];
    this.event = [];
    this.awake = null;
    this.rms = Object.create(null);    /* the names in it come from the jar */
    this.sounds = new Set();
    this.props = {};
    this.lines = [];
    this.held = {};
    this.keys = this.latch = 0;
    this.kind = 0;
    this.row = 0;
    this.commands = [];
    this.pointer = false;
    M.Host.call(this, container, def, win);
    this.ui = el('div', 'j2ui');
    this.ui.hidden = true;
    this.canvas.parentNode.appendChild(this.ui);
    /* What the input engine asks about the current screen. */
    this.disp.current = {
      hasPointerEvents: function () { return self.kind === 0 && self.pointer; },
      pointerPressed: function (x, y) { self.post(POINTER_DOWN, x, y); },
      pointerDragged: function (x, y) {
        var last = self.queue[self.queue.length - 1];
        if (last && last[0] === POINTER_MOVE) { last[1] = x; last[2] = y; } else self.post(POINTER_MOVE, x, y);
      },
      pointerReleased: function (x, y) { self.post(POINTER_UP, x, y); }
    };
  }
  JarHost.prototype = Object.create(M.Host.prototype);
  JarHost.prototype.constructor = JarHost;
  var H = JarHost.prototype;

  H.invalidate = H.flush = H.renderSoft = H.armAlert = function () {};

  H.post = function (type, a, b, text) {
    if (this.dead && type !== CLOSE) return;
    if (arguments.length === 1 && this.queue.some(function (e) { return e[0] === type; })) return;
    this.queue.push([type, a, b, text]);
    if (this.awake) this.awake();
  };

  H.log = function (line) {
    this.lines.push(line);
    if (this.lines.length > 200) this.lines.shift();
    console.debug('J2ME ' + this.def.name + ': ' + line);
  };

  H.start = function () {
    var self = this;
    M.host = this;
    this.kind = 1;
    this.message('Starting…');
    jarBytes(this.def.jar).then(function (bytes) {
      if (self.dead) return;
      if (!bytes) throw new J.Damaged('the .jar file is gone, add it again');
      var files = J.unzip(bytes);
      self.props = J.manifest(files);
      var vm = self.vm = new J.Machine(files, self);
      var thread = vm.make(vm.need('java/lang/Thread'));
      vm.set(thread, 'name', vm.str('main'));
      vm.set(thread, 'priority', 5);
      vm.set(thread, 'started', 1);
      vm.set(thread, 'alive', 1);
      vm.spawn(thread, vm.need('quant/Main').own['main(' + S1 + ')V'], [vm.str(self.def.main.replace(/\//g, '.'))]);
    }).catch(function (e) { console.error('J2ME', e); self.failed(String(e && e.message || e)); });
  };

  H.message = function (title, text) {
    this.heading = [title, null];
    this.draft = el('div', 'j2ui-body');
    if (text) this.draft.appendChild(el('div', 'j2ui-item', text));
    this.setCommands([]);
    this.showScreen();
  };

  H.failed = function (what) {
    var why = /NoClassDefFoundError: javax\/microedition\/m3g/.test(what) ? 'This is a 3D (M3G) game. Those are not supported.'
      : /NoClassDefFoundError|NoSuchMethodError|UnsatisfiedLinkError/.test(what) ? 'It needs a phone feature that Quant OS does not have.' : 'It stopped with an error.';
    this.kind = 1;
    this.message('Could not start', why + '\n\n' + what);
  };

  H.showScreen = function () {
    this.closeMenu();
    if (this.kind !== 2) this.move = this.open = null;
    var ui = this.ui, focus = ui.contains(document.activeElement);
    var scroll = this.kind === this.lastKind && ui.querySelector('.j2ui-body') ? ui.querySelector('.j2ui-body').scrollTop : 0;
    this.lastKind = this.kind;
    ui.textContent = '';
    ui.hidden = this.kind === 0;
    if (focus && document.activeElement && document.activeElement !== document.body) document.activeElement.blur();
    if (this.kind === 0) return;
    if (this.heading[0]) ui.appendChild(el('div', 'j2ui-title', this.heading[0]));
    if (this.heading[1]) ui.appendChild(el('div', 'j2ui-ticker', this.heading[1]));
    ui.appendChild(this.draft);
    this.draft.scrollTop = scroll;
  };

  /* Right key: back or exit. Left key: the only other command, or a menu. */
  H.setCommands = function (list) {
    this.commands = list = list.slice().sort(function (a, b) { return a.priority - b.priority; });
    this.closeMenu();
    var order = [2, 7, 3, 6], right = null;
    order.some(function (t) { return (right = list.filter(function (c) { return c.type === t; })[0]); });
    var rest = list.filter(function (c) { return c !== right; });
    if (!right && rest.length === 2) right = rest.pop();
    this.softCmds = { left: rest.length > 1 ? { menu: rest, label: 'Options' } : rest[0] || null, right: right || null };
    this.softLeft.textContent = this.softCmds.left ? this.softCmds.left.label : this.kind === 0 ? 'Left key' : '—';
    this.softRight.textContent = right ? right.label : this.kind === 0 ? 'Right key' : '—';
    this.softLeft.disabled = this.softRight.disabled = false;
  };

  H.softClick = function (which) {
    var c = this.softCmds[which];
    if (this.menu && which === 'right') { this.closeMenu(); return; }
    if (!c) {
      /* Many games draw their own menu and read the soft keys themselves. */
      if (this.kind === 0) { var code = which === 'left' ? -6 : -7, self = this; this.key(code, true); setTimeout(function () { self.key(code, false); }, 80); }
      return;
    }
    if (c.menu) { if (this.menu) this.closeMenu(); else this.openMenu(c.menu); return; }
    this.closeMenu();
    this.post(COMMAND, c.i, 0);
  };

  H.openMenu = function (list) {
    var self = this, m = this.menu = el('div', 'j2ui-menu');
    this.menuAt = 0;
    list.forEach(function (c, i) {
      var b = el('button', 'j2ui-row' + (i ? '' : ' sel'), c.label);
      b.type = 'button';
      b.onclick = function () { self.closeMenu(); self.post(COMMAND, c.i, 0); };
      m.appendChild(b);
    });
    this.canvas.parentNode.appendChild(m);
  };
  H.closeMenu = function () { if (this.menu) { this.menu.remove(); this.menu = null; } };

  H.key = function (code, down) {
    if (this.dead) return;
    var step = code === -1 ? -1 : code === -2 ? 1 : 0;
    if (this.menu) {
      if (!down) return;
      var rows = this.menu.children;
      if (code === -5) { rows[this.menuAt].click(); return; }
      rows[this.menuAt].classList.remove('sel');
      this.menuAt = (this.menuAt + step + rows.length) % rows.length;
      rows[this.menuAt].classList.add('sel');
      return;
    }
    if (this.kind !== 0) {
      if (!down) return;
      if (code === -6 || code === -7) this.softClick(code === -6 ? 'left' : 'right');
      else if (this.kind === 2 && this.move) { if (step) this.move(step); else if (code === -5) this.open(); }
      else if (step) this.ui.querySelector('.j2ui-body').scrollBy(0, step * 40);
      else if (code === -5 && this.kind === 3) this.softClick('left');
      return;
    }
    var bit = ACTION[code] ? 1 << ACTION[code] : 0;
    if (down) { this.keys |= bit; this.latch |= bit; } else this.keys &= ~bit;
    this.post(down ? this.held[code] ? KEY_REPEAT : KEY_DOWN : KEY_UP, code, 0);
    this.held[code] = down;
  };

  /* The app ended by itself. */
  H.quit = function () {
    var self = this;
    this.end();
    setTimeout(function () { if (self.win) Q.wm.close(self.win); }, 0);
  };
  H.end = function () {
    if (this.vm) { this.vm.stop(); this.vm = null; }
    this.sounds.forEach(function (s) { s.finish(false); });
  };
  /* The user closed the window: destroyApp() may still save the game. */
  H.destroy = function () {
    if (this.dead) return;
    var self = this;
    this.post(CLOSE);
    this.dead = true;
    this.sounds.forEach(function (s) { s.finish(false); });
    setTimeout(function () { self.end(); }, 1500);
    if (Q.input) Q.input.unregister(this);
    if (M.host === this) M.host = null;
  };

  /* ---------------- installed jars ----------------
     The files are in IndexedDB; Q.store 'j2me.jars' lists the apps in them. */
  var SIZES = ['128×128', '128×160', '176×208', '176×220', '208×208', '240×320', '320×240', '360×640'];
  function db(mode, work) {
    return new Promise(function (ok, no) {
      var r = indexedDB.open('quant-j2me', 1);
      r.onupgradeneeded = function () { r.result.createObjectStore('jars'); };
      r.onerror = function () { no(new Error('the app storage could not be opened')); };
      r.onsuccess = function () {
        var d = r.result, t = d.transaction('jars', mode), q = work(t.objectStore('jars'));
        t.oncomplete = function () { d.close(); ok(q.result); };
        t.onerror = t.onabort = function () { d.close(); no(new Error('there is not enough storage for this app')); };
      };
    });
  }
  function jarBytes(id) { return db('readonly', function (s) { return s.get(id); }); }

  function listed() { return Q.store.get('j2me.jars', []); }
  function keep(list) { Q.store.set('j2me.jars', list); }

  function register(a) {
    M.install({
      id: a.id, jar: a.jar, main: a.main, name: a.name, vendor: a.vendor, version: a.version, size: a.size, image: a.image,
      desc: 'Added by you', w: a.w, h: a.h, host: JarHost, sizes: SIZES,
      resize: function (s) {
        var p = s.split('×');
        this.w = a.w = +p[0];
        this.h = a.h = +p[1];
        keep(listed().map(function (x) { return x.id === a.id ? a : x; }));
      },
      remove: function () {
        var left = listed().filter(function (x) { return x.id !== a.id; });
        keep(left);
        M.installed = M.installed.filter(function (d) { return d.id !== a.id; });
        if (left.some(function (x) { return x.jar === a.jar; })) return;
        Q.store.keys().forEach(function (k) { if (k.indexOf('rms.jar.' + a.jar + '.') === 0) Q.store.del(k); });
        db('readwrite', function (s) { return s.delete(a.jar); }).catch(function (e) { console.error(e); });
      }
    });
  }

  function dataUrl(files, path) {
    var f = files[String(path || '').trim().replace(/^\/+/, '')];
    if (!f) return '';
    try {
      var b = f();
      if (b.length > 24000 || b[0] !== 0x89 || b[1] !== 0x50) return '';
      return 'data:image/png;base64,' + btoa(String.fromCharCode.apply(null, b));
    } catch (e) { return ''; }
  }

  M.addJar = function (file) {
    if (/\.jad$/i.test(file.name)) return Promise.reject(new Error('That is only the description (.jad). Pick the .jar file.'));
    if (file.size > 32 << 20) return Promise.reject(new Error('This file is too big for a phone app.'));
    return new Response(file).arrayBuffer().then(function (buf) {
      var bytes = new Uint8Array(buf), files = J.unzip(bytes), m = J.manifest(files), apps = [];
      for (var i = 1; m['MIDlet-' + i]; i++) {
        var p = m['MIDlet-' + i].split(',');
        if (p.length >= 3) apps.push({ name: p[0].trim(), icon: p[1], main: p[2].trim().replace(/\./g, '/') });
      }
      if (!apps.length) throw new Error('This .jar is not a J2ME phone app.');
      apps.forEach(function (a) { if (!files[a.main + '.class']) throw new Error('This .jar is damaged: ' + a.main + ' is missing.'); });
      /* The same game keeps its saves when a new version is added. */
      var id = '', h = 0x811c9dc5, h2 = 5381, key = [m['MIDlet-Vendor'], m['MIDlet-Name'] || apps[0].name, apps[0].main].join('\n');
      for (i = 0; i < key.length; i++) { h = Math.imul(h ^ key.charCodeAt(i), 0x01000193); h2 = Math.imul(h2, 33) + key.charCodeAt(i) | 0; }
      id = (h >>> 0).toString(36) + (h2 >>> 0).toString(36);
      var size = /(\d+)\s*[,x×]\s*(\d+)/.exec(m['Nokia-MIDlet-Original-Display-Size'] || m['MIDlet-Screen-Size'] || '') || [0, 240, 320];
      var s = size[1] + '×' + size[2];
      if (SIZES.indexOf(s) < 0) s = '240×320';
      return db('readwrite', function (st) { return st.put(bytes, id); }).then(function () {
        var list = listed().filter(function (x) { return x.jar !== id; });
        M.installed = M.installed.filter(function (d) { return d.jar !== id; });
        apps.forEach(function (a, n) {
          var e = { id: 'jar-' + id + '-' + n, jar: id, main: a.main, name: a.name || m['MIDlet-Name'] || file.name, vendor: m['MIDlet-Vendor'] || 'Unknown',
            version: m['MIDlet-Version'] || '?', size: Q.bytes(bytes.length), image: dataUrl(files, a.icon) || dataUrl(files, m['MIDlet-Icon']), w: +s.split('×')[0], h: +s.split('×')[1] };
          list.push(e);
          register(e);
        });
        keep(list);
        return apps.map(function (a) { return a.name; });
      });
    });
  };

  try { listed().forEach(register); } catch (e) { console.error('J2ME list', e); }
})();
