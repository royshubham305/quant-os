/* Quant OS — Java machine for J2ME apps (CLDC 1.1 / MIDP 2.0).
   Runs the class files of a real .jar in an interpreter. The phone's library is
   written in Java (j2me/src); only what Java cannot do itself is native here.
   A jar can reach nothing but these natives: no page, no files, no network.
   Edit j2me/jvm.js, then run j2me/build.sh; do not edit the copy in the page. */
(function () {
  'use strict';
  var LIBRARY = '@LIBRARY@';

  /* ---------------- zip ---------------- */
  function Damaged(what) { this.message = what; }
  Damaged.prototype.toString = function () { return this.message; };

  var LEN = [3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31, 35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258];
  var LEXT = [0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0];
  var DIST = [1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193, 257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577];
  var DEXT = [0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13];
  var ORDER = [16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15];

  function huffman(lengths) {
    var count = new Uint16Array(16), offs = new Uint16Array(16), symbol = new Uint16Array(lengths.length), i;
    for (i = 0; i < lengths.length; i++) count[lengths[i]]++;
    count[0] = 0;
    for (i = 1; i < 16; i++) offs[i] = offs[i - 1] + count[i - 1];
    for (i = 0; i < lengths.length; i++) if (lengths[i]) symbol[offs[lengths[i]]++] = i;
    return { count: count, symbol: symbol };
  }

  /* size may be unknown (-1). Older WebViews have no DecompressionStream. */
  function inflate(src, size) {
    var out = new Uint8Array(size >= 0 ? size : src.length * 4 + 1024), at = 0;
    var pos = 0, hold = 0, have = 0;
    function bits(n) {
      while (have < n) {
        if (pos >= src.length) throw new Damaged('the file ends too early');
        hold |= src[pos++] << have;
        have += 8;
      }
      var v = hold & ((1 << n) - 1);
      hold >>>= n;
      have -= n;
      return v;
    }
    function symbol(h) {
      var code = 0, first = 0, index = 0;
      for (var len = 1; len < 16; len++) {
        code |= bits(1);
        var c = h.count[len];
        if (code - c < first) return h.symbol[index + (code - first)];
        index += c;
        first = (first + c) << 1;
        code <<= 1;
      }
      throw new Damaged('damaged compressed data');
    }
    function room(n) {
      if (at + n <= out.length) return;
      if (size >= 0) throw new Damaged('damaged compressed data');
      var bigger = new Uint8Array(Math.max(out.length * 2, at + n));
      bigger.set(out);
      out = bigger;
    }
    var fixedL, fixedD, last = 0, i, n;
    while (!last) {
      last = bits(1);
      var type = bits(2);
      if (type === 0) {
        hold = have = 0;
        n = src[pos] | src[pos + 1] << 8;
        pos += 4;
        if (pos + n > src.length) throw new Damaged('the file ends too early');
        room(n);
        out.set(src.subarray(pos, pos + n), at);
        at += n;
        pos += n;
        continue;
      }
      if (type === 3) throw new Damaged('damaged compressed data');
      var L, D;
      if (type === 1) {
        if (!fixedL) {
          var f = new Uint8Array(288);
          for (i = 0; i < 288; i++) f[i] = i < 144 ? 8 : i < 256 ? 9 : i < 280 ? 7 : 8;
          fixedL = huffman(f);
          fixedD = huffman(new Uint8Array(30).fill(5));
        }
        L = fixedL;
        D = fixedD;
      } else {
        var nl = bits(5) + 257, nd = bits(5) + 1, nc = bits(4) + 4;
        var lens = new Uint8Array(19);
        for (i = 0; i < nc; i++) lens[ORDER[i]] = bits(3);
        var H = huffman(lens), all = new Uint8Array(nl + nd);
        for (i = 0; i < nl + nd;) {
          var s = symbol(H);
          if (s < 16) { all[i++] = s; continue; }
          var v = 0;
          if (s === 16) { v = all[i - 1]; n = 3 + bits(2); }
          else n = s === 17 ? 3 + bits(3) : 11 + bits(7);
          while (n-- && i < nl + nd) all[i++] = v;
        }
        L = huffman(all.subarray(0, nl));
        D = huffman(all.subarray(nl));
      }
      for (;;) {
        var c = symbol(L);
        if (c < 256) { room(1); out[at++] = c; continue; }
        if (c === 256) break;
        c -= 257;
        if (c > 28) throw new Damaged('damaged compressed data');
        n = LEN[c] + bits(LEXT[c]);
        var d = symbol(D);
        var back = DIST[d] + bits(DEXT[d]);
        if (!(back <= at)) throw new Damaged('damaged compressed data');
        room(n);
        for (; n--; at++) out[at] = out[at - back];
      }
    }
    return at === out.length ? out : out.slice(0, at);
  }

  function latin1(b) {
    var s = '';
    for (var i = 0; i < b.length; i += 8192) s += String.fromCharCode.apply(null, b.subarray(i, i + 8192));
    return s;
  }
  function utf8(b) { return new TextDecoder().decode(b); }

  /* name -> function returning the bytes */
  function unzip(b) {
    var v = new DataView(b.buffer, b.byteOffset, b.byteLength), files = Object.create(null);
    var end = b.length - 22;
    while (end >= 0 && v.getUint32(end, true) !== 0x06054b50) end--;
    if (end < 0) throw new Damaged('this is not a .jar file');
    var n = v.getUint16(end + 10, true), at = v.getUint32(end + 16, true);
    try {
      while (n--) {
        if (v.getUint32(at, true) !== 0x02014b50) throw new Damaged('damaged .jar file');
        var nameLen = v.getUint16(at + 28, true);
        var name = utf8(b.subarray(at + 46, at + 46 + nameLen));
        files[name] = (function (method, packed, size, head) {
          return function () {
            if (size > 32 << 20) throw new Damaged('a file in the .jar is too big');
            var from = head + 30 + v.getUint16(head + 26, true) + v.getUint16(head + 28, true);
            var data = b.subarray(from, from + packed);
            if (method === 0) return data.slice();
            if (method === 8) return inflate(data, size);
            throw new Damaged('unknown compression in the .jar');
          };
        })(v.getUint16(at + 10, true), v.getUint32(at + 20, true), v.getUint32(at + 24, true), v.getUint32(at + 42, true));
        at += 46 + nameLen + v.getUint16(at + 30, true) + v.getUint16(at + 32, true);
      }
    } catch (e) {
      throw e instanceof Damaged ? e : new Damaged('damaged .jar file');
    }
    return files;
  }

  /* Manifest: "Key: value", a line starting with a space continues the last. */
  function manifest(files) {
    var name = Object.keys(files).filter(function (f) { return f.toUpperCase() === 'META-INF/MANIFEST.MF'; })[0];
    var out = {};
    if (!name) return out;
    utf8(files[name]()).replace(/\r\n?/g, '\n').replace(/\n /g, '').split('\n').forEach(function (l) {
      var i = l.indexOf(':');
      if (i > 0) out[l.slice(0, i).trim()] = l.slice(i + 1).trim();
    });
    return out;
  }

  /* ---------------- class files ---------------- */
  function mutf8(b, at, n) {
    var s = '', end = at + n;
    while (at < end) {
      var c = b[at++];
      if (c < 0x80) s += String.fromCharCode(c);
      else if (c < 0xe0) s += String.fromCharCode((c & 0x1f) << 6 | b[at++] & 0x3f);
      else { s += String.fromCharCode((c & 0x0f) << 12 | (b[at] & 0x3f) << 6 | b[at + 1] & 0x3f); at += 2; }
    }
    return s;
  }

  var STATIC = 8, SYNC = 32, NATIVE = 256, INTERFACE = 512, ABSTRACT = 1024;

  function parse(b) {
    var v = new DataView(b.buffer, b.byteOffset, b.byteLength), p = 10;
    function u1() { return b[p++]; }
    function u2() { p += 2; return v.getUint16(p - 2); }
    function u4() { p += 4; return v.getUint32(p - 4); }
    if (b.length < 24 || v.getUint32(0) !== 0xcafebabe) throw new Damaged('damaged class file');
    var n = v.getUint16(8), cp = new Array(n), i;
    for (i = 1; i < n; i++) {
      var t = u1();
      if (t === 1) { var l = u2(); cp[i] = mutf8(b, p, l); p += l; }
      else if (t === 3) { cp[i] = { t: 3, v: v.getInt32(p) }; p += 4; }
      else if (t === 4) { cp[i] = { t: 4, v: v.getFloat32(p) }; p += 4; }
      else if (t === 5) { cp[i++] = { t: 5, v: v.getBigInt64(p) }; p += 8; }
      else if (t === 6) { cp[i++] = { t: 6, v: v.getFloat64(p) }; p += 8; }
      else if (t === 7 || t === 8) cp[i] = { t: t, i: u2() };
      else if (t >= 9 && t <= 12) { cp[i] = { t: t, a: u2(), b: u2() }; }
      else throw new Damaged('unsupported class file (constant ' + t + ')');
    }
    function cls(i) { return i ? cp[cp[i].i] : null; }
    var c = { cp: cp, flags: u2(), name: cls(u2()), superName: cls(u2()), interfaceNames: [], fieldList: [], methodList: [] };
    for (n = u2(); n--;) c.interfaceNames.push(cls(u2()));
    function members(add) {
      for (var n = u2(); n--;) {
        var m = { flags: u2(), name: cp[u2()], desc: cp[u2()] };
        for (var a = u2(); a--;) {
          var name = cp[u2()], len = u4(), next = p + len;
          if (name === 'ConstantValue') m.value = cp[u2()];
          else if (name === 'Code') {
            m.maxStack = u2();
            m.maxLocals = u2();
            var cl = u4();
            m.bytes = b.subarray(p, p + cl);
            p += cl;
            m.handlers = [];
            for (var e = u2(); e--;) m.handlers.push({ from: u2(), to: u2(), at: u2(), type: cls(u2()) });
          }
          p = next;
        }
        add.push(m);
      }
    }
    members(c.fieldList);
    members(c.methodList);
    return c;
  }

  /* ---------------- values ----------------
     int, short, byte, char, boolean, float, double: JS numbers
     long: BigInt; long and double take two stack slots, the second unused
     references: Obj or null */
  function Obj(c) { this.c = c; this.f = null; this.a = null; this.s = null; this.x = null; this.m = null; this.h = 0; }
  var hashes = 1;
  function hash(o) { return o.h || (o.h = (Math.imul(hashes++, 0x9e3779b1) >>> 1) | 1); }

  function Thrown(o) { this.o = o; }
  /* Returned by a native that must wait: the promise's value is the result. */
  function Later(promise) { this.promise = promise; }
  /* Returned by a native that has already changed the thread itself. */
  var SWITCHED = {};

  var ZERO = { B: 0, C: 0, S: 0, I: 0, Z: 0, F: 0, D: 0, J: 0n };
  var ARRAYS = { B: Int8Array, Z: Int8Array, C: Uint16Array, S: Int16Array, I: Int32Array, F: Float32Array, D: Float64Array, J: BigInt64Array };
  var NEWARRAY = { 4: '[Z', 5: '[C', 6: '[F', 7: '[D', 8: '[B', 9: '[S', 10: '[I', 11: '[J' };

  function argTypes(desc) {
    var out = [], i = 1;
    while (desc[i] !== ')') {
      var s = i;
      while (desc[i] === '[') i++;
      if (desc[i] === 'L') i = desc.indexOf(';', i);
      out.push(desc.slice(s, ++i));
    }
    return out;
  }

  /* ---------------- the machine ---------------- */
  var libraryClasses = null;
  function library() {
    if (libraryClasses) return libraryClasses;
    var s = atob(LIBRARY), b = new Uint8Array(s.length), i;
    for (i = 0; i < s.length; i++) b[i] = s.charCodeAt(i);
    b = inflate(b, -1);
    libraryClasses = Object.create(null);
    for (i = 0; i < b.length;) {
      var n = (b[i] << 24 | b[i + 1] << 16 | b[i + 2] << 8 | b[i + 3]) >>> 0, bytes = b.subarray(i + 4, i + 4 + n);
      libraryClasses[parse(bytes).name] = bytes;
      i += 4 + n;
    }
    return libraryClasses;
  }

  function Machine(files, host) {
    this.files = files;
    this.host = host;
    this.classes = Object.create(null);
    this.strings = new Map();
    this.threads = [];
    this.current = null;
    this.dead = false;
    this.timer = null;
    this.executed = 0;
    var self = this;
    /* Unlike setTimeout, a message is not held back by 4 ms each time. */
    this.channel = new MessageChannel();
    this.channel.port1.onmessage = function () { self.posted = false; self.turn(); };
    this.posted = false;
  }
  var P = Machine.prototype;

  P.load = function (name) {
    var c = this.classes[name];
    if (c) return c;
    if (name[0] === '[') return this.arrayClass(name);
    var lib = library()[name], bytes = lib;
    if (!bytes) {
      var f = this.files[name + '.class'];
      if (!f) return null;
      bytes = f();
    }
    c = parse(bytes);
    if (c.name !== name) throw new Damaged('damaged class file: ' + name);
    c.lib = !!lib;
    c.sup = null;
    /* Marked before its parents are loaded, so a class that extends itself
       is an error and not an endless loop. */
    if (this.loading && this.loading[name]) this.fail('java/lang/LinkageError', 'circular class ' + name);
    (this.loading = this.loading || {})[name] = true;
    try {
      if (c.superName) c.sup = this.need(c.superName);
      c.interfaces = c.interfaceNames.map(this.need, this);
    } finally { delete this.loading[name]; }
    var up = c.sup, self = this;
    c.supers = Object.create(up ? up.supers : null);
    c.supers[name] = true;
    c.interfaces.forEach(function (i) { for (var k in i.supers) c.supers[k] = true; });
    c.vt = Object.create(up ? up.vt : null);
    c.own = Object.create(null);
    c.statics = [];
    c.staticAt = Object.create(null);
    c.fieldAt = Object.create(up ? up.fieldAt : null);
    c.zero = up ? up.zero.slice() : [];
    c.fieldList.forEach(function (f) {
      var z = f.desc in ZERO ? ZERO[f.desc] : null, key = f.name + ':' + f.desc;
      if (f.flags & STATIC) {
        c.staticAt[key] = c.statics.length;
        if (f.value !== undefined) z = f.value.t === 8 ? self.intern(c.cp[f.value.i]) : f.value.v;
        c.statics.push(z);
      } else {
        c.fieldAt[key] = c.zero.length;
        if (!(f.name in c.fieldAt) || !Object.prototype.hasOwnProperty.call(c.fieldAt, f.name)) c.fieldAt[f.name] = c.zero.length;
        c.zero.push(z);
      }
    });
    c.methodList.forEach(function (m) {
      m.c = c;
      m.key = m.name + m.desc;
      m.args = argTypes(m.desc);
      m.slots = m.args.reduce(function (n, t) { return n + (t === 'J' || t === 'D' ? 2 : 1); }, m.flags & STATIC ? 0 : 1);
      m.ret = m.desc[m.desc.indexOf(')') + 1];
      m.code = null;
      if (m.flags & NATIVE) m.fn = lib ? NATIVES[name + '.' + m.key] : null;
      c.own[m.key] = m;
      if (!(m.flags & STATIC) && m.name[0] !== '<') c.vt[m.key] = m;
    });
    c.state = 0;            /* 0 new, 1 being initialised, 2 ready, 3 failed */
    c.elem = null;
    this.classes[name] = c;
    return c;
  };

  P.need = function (name) {
    var c = this.load(name);
    if (!c) this.fail('java/lang/NoClassDefFoundError', name);
    return c;
  };

  P.arrayClass = function (name) {
    var e = name.slice(1), elem = null;
    if (e[0] === 'L') { elem = this.load(e.slice(1, -1)); if (!elem) return null; }
    else if (e[0] === '[') { elem = this.load(e); if (!elem) return null; }
    else if (!(e in ARRAYS)) return null;
    var o = this.need('java/lang/Object');
    var c = { name: name, sup: o, vt: o.vt, own: Object.create(null), supers: Object.create(o.supers), interfaces: [],
      fieldAt: o.fieldAt, staticAt: {}, zero: [], state: 2, elem: elem, type: e, flags: 0, lib: true,
      make: ARRAYS[e] || null };
    c.supers[name] = c.supers['java/lang/Cloneable'] = c.supers['java/io/Serializable'] = true;
    return (this.classes[name] = c);
  };

  /* May a value of class a be used as class b? */
  P.fits = function (a, b) {
    if (a === b || a.supers[b.name]) return true;
    return !!(a.elem && b.elem && this.fits(a.elem, b.elem));
  };

  P.make = function (c) { var o = new Obj(c); o.f = c.zero.slice(); return o; };

  P.array = function (name, n) {
    if (n < 0) this.fail('java/lang/NegativeArraySizeException', String(n));
    if (n > 64 << 20) this.fail('java/lang/OutOfMemoryError', 'array of ' + n);
    var c = this.classes[name] || this.need(name), o = new Obj(c);
    o.a = c.make ? new c.make(n) : new Array(n).fill(null);
    return o;
  };
  P.wrap = function (name, data) { var o = new Obj(this.classes[name] || this.need(name)); o.a = data; return o; };

  P.str = function (s) {
    if (s == null) return null;
    var o = new Obj(this.classes['java/lang/String'] || this.need('java/lang/String'));
    o.s = s;
    return o;
  };
  P.intern = function (s) {
    var o = this.strings.get(s);
    if (!o) this.strings.set(s, o = this.str(s));
    return o;
  };

  P.get = function (o, field) { return o.f[o.c.fieldAt[field]]; };
  P.set = function (o, field, v) { o.f[o.c.fieldAt[field]] = v; };

  /* Throws a Java exception from JS. */
  P.fail = function (name, message) {
    var o = this.make(this.load(name));
    this.set(o, 'message', this.str(message == null ? null : message));
    o.x = this.trace(0);
    throw new Thrown(o);
  };

  P.trace = function (skip) {
    var t = this.current, out = '';
    if (!t) return out;
    var i = t.frames.length - 1 - skip;
    while (i > 0 && t.frames[i].m.name === '<init>' && t.frames[i].m.c.supers['java/lang/Throwable']) i--;
    for (var n = 0; i >= 0 && n < 24; i--, n++) {
      var m = t.frames[i].m;
      out += '\n\tat ' + m.c.name.replace(/\//g, '.') + '.' + m.name;
    }
    return out;
  };

  P.findMethod = function (c, key) {
    for (var k = c; k; k = k.sup) if (k.own[key]) return k.own[key];
    for (k = c; k; k = k.sup) {
      for (var i = 0; i < k.interfaces.length; i++) {
        var m = this.findMethod(k.interfaces[i], key);
        if (m) return m;
      }
    }
    return null;
  };

  /* ---------------- decoding ----------------
     Each instruction gets an index, so jumps become plain numbers. a and b
     hold small operands, o whatever the instruction resolves to. Some
     instructions rewrite themselves once their operand is known (200+). */
  var GETF = 210, PUTF = 211, GETS = 212, PUTS = 213, INVS = 214, INVV = 215, INVX = 216, NEWQ = 217, LDCQ = 218, GETF2 = 219, PUTF2 = 220, GETS2 = 221, PUTS2 = 222;

  function decode(m) {
    var b = m.bytes, n = b.length, index = new Int32Array(n + 1).fill(-1), count = 0, p = 0;
    function s1(i) { return b[i] << 24 >> 24; }
    function u2(i) { return b[i] << 8 | b[i + 1]; }
    function s2(i) { return u2(i) << 16 >> 16; }
    function s4(i) { return b[i] << 24 | b[i + 1] << 16 | b[i + 2] << 8 | b[i + 3]; }
    function size(p) {
      var c = b[p], q;
      if (c === 0x10 || c === 0x12 || c >= 0x15 && c <= 0x19 || c >= 0x36 && c <= 0x3a || c === 0xa9 || c === 0xbc) return 2;
      if (c === 0x11 || c === 0x13 || c === 0x14 || c === 0x84 || c >= 0x99 && c <= 0xa8 || c >= 0xb2 && c <= 0xb8 ||
          c === 0xbb || c === 0xbd || c === 0xc0 || c === 0xc1 || c === 0xc6 || c === 0xc7) return 3;
      if (c === 0xc5) return 4;
      if (c === 0xb9 || c === 0xba || c === 0xc8 || c === 0xc9) return 5;
      if (c === 0xc4) return b[p + 1] === 0x84 ? 6 : 4;
      if (c === 0xaa) { q = p + 4 & ~3; return q + 12 + 4 * (s4(q + 8) - s4(q + 4) + 1) - p; }
      if (c === 0xab) { q = p + 4 & ~3; return q + 8 + 8 * s4(q + 4) - p; }
      return 1;
    }
    for (p = 0; p < n;) { index[p] = count++; var z = size(p); if (z < 1) throw new Damaged('damaged method'); p += z; }
    index[n] = count;
    function to(p) { var i = p >= 0 && p <= n ? index[p] : -1; if (i < 0) throw new Damaged('damaged method'); return i; }
    var op = new Uint8Array(count), A = new Int32Array(count), B = new Int32Array(count), O = new Array(count).fill(null), i = 0;
    for (p = 0; p < n; p += size(p), i++) {
      var c = b[p], q, k;
      op[i] = c;
      if (c <= 0x0f) { continue; }
      if (c === 0x10) { op[i] = 0x11; A[i] = s1(p + 1); }
      else if (c === 0x11) A[i] = s2(p + 1);
      else if (c === 0x12) { op[i] = 0x12; A[i] = b[p + 1]; }
      else if (c === 0x13) { op[i] = 0x12; A[i] = u2(p + 1); }
      else if (c === 0x14) A[i] = u2(p + 1);
      else if (c >= 0x15 && c <= 0x19 || c >= 0x36 && c <= 0x3a || c === 0xa9) A[i] = b[p + 1];
      else if (c >= 0x1a && c <= 0x2d) { op[i] = 0x15 + (c - 0x1a >> 2); A[i] = c - 0x1a & 3; }
      else if (c >= 0x3b && c <= 0x4e) { op[i] = 0x36 + (c - 0x3b >> 2); A[i] = c - 0x3b & 3; }
      else if (c === 0x84) { A[i] = b[p + 1]; B[i] = s1(p + 2); }
      else if (c >= 0x99 && c <= 0xa8 || c === 0xc6 || c === 0xc7) A[i] = to(p + s2(p + 1));
      else if (c === 0xc8 || c === 0xc9) { op[i] = c === 0xc8 ? 0xa7 : 0xa8; A[i] = to(p + s4(p + 1)); }
      else if (c >= 0xb2 && c <= 0xb9 || c === 0xbb || c === 0xbd || c === 0xc0 || c === 0xc1) A[i] = u2(p + 1);
      else if (c === 0xba) throw new Damaged('needs a newer Java than phones had');
      else if (c === 0xbc) A[i] = b[p + 1];
      else if (c === 0xc5) { A[i] = u2(p + 1); B[i] = b[p + 3]; }
      else if (c === 0xc4) { op[i] = b[p + 1]; A[i] = u2(p + 2); if (op[i] === 0x84) B[i] = s2(p + 4); }
      else if (c === 0xaa) {
        q = p + 4 & ~3;
        var table = [];
        for (k = 0; k <= s4(q + 8) - s4(q + 4); k++) table.push(to(p + s4(q + 12 + 4 * k)));
        A[i] = to(p + s4(q));
        B[i] = s4(q + 4);
        O[i] = table;
      } else if (c === 0xab) {
        q = p + 4 & ~3;
        var map = new Map();
        for (k = 0; k < s4(q + 4); k++) map.set(s4(q + 8 + 8 * k), to(p + s4(q + 12 + 8 * k)));
        A[i] = to(p + s4(q));
        O[i] = map;
      }
      /* iload and fload do the same here, and so on */
      c = op[i];
      if (c === 0x17 || c === 0x19) op[i] = 0x15;
      else if (c === 0x18) op[i] = 0x16;
      else if (c === 0x38 || c === 0x3a) op[i] = 0x36;
      else if (c === 0x39) op[i] = 0x37;
    }
    m.op = op;
    m.A = A;
    m.B = B;
    m.O = O;
    m.catches = m.handlers.map(function (h) { return { from: to(h.from), to: to(h.to), at: to(h.at), type: h.type }; });
    m.code = true;
  }

  function Frame(m, L) {
    this.m = m;
    this.L = L;
    this.S = new Array(m.maxStack + 2);
    this.sp = 0;
    this.pc = 0;
    this.lock = null;
    this.init = null;       /* the class whose <clinit> this is */
  }

  /* ---------------- threads ---------------- */
  var READY = 0, SLEEP = 1, BLOCKED = 2, WAITING = 3, PENDING = 4, DONE = 5;

  function Thread(obj) {
    this.obj = obj;
    this.frames = [];
    this.state = READY;
    this.wake = 0;
    this.on = null;         /* the object it waits for */
    this.depth = 0;
    this.interrupted = false;
    this.toss = null;       /* exception to throw when it runs again */
  }

  P.push = function (t, m, L) {
    if (m.flags & ABSTRACT || !m.bytes) this.fail('java/lang/AbstractMethodError', m.c.name + '.' + m.name);
    if (t.frames.length > 700) this.fail('java/lang/StackOverflowError');
    if (!m.code) {
      try { decode(m); }
      catch (e) { if (e instanceof Damaged) this.fail('java/lang/LinkageError', m.c.name + ': ' + e.message); throw e; }
    }
    var f = new Frame(m, L);
    if (m.flags & SYNC) {
      var o = m.flags & STATIC ? this.classObject(m.c) : L[0];
      f.lock = o;
      t.frames.push(f);
      if (!this.enter(t, o)) return f;
    } else t.frames.push(f);
    return f;
  };

  P.classObject = function (c) {
    if (!c.object) { c.object = new Obj(this.need('java/lang/Class')); c.object.x = c; }
    return c.object;
  };

  P.spawn = function (obj, m, L) {
    var t = new Thread(obj), was = this.current;
    this.current = t;
    try { this.push(t, m, L); } finally { this.current = was; }
    this.threads.push(t);
    this.poke();
    return t;
  };

  /* Takes o's lock, or leaves the thread blocked and returns false. */
  P.enter = function (t, o) {
    var m = o.m || (o.m = { owner: null, count: 0 });
    if (m.owner === null || m.owner === t) { m.owner = t; m.count++; return true; }
    t.state = BLOCKED;
    t.on = o;
    t.depth = 1;
    return false;
  };
  P.leave = function (t, o) {
    var m = o.m;
    if (!m || m.owner !== t) this.fail('java/lang/IllegalMonitorStateException');
    if (--m.count === 0) m.owner = null;
  };

  /* Runs <clinit> first if needed. False: the instruction must run again. */
  P.ready = function (t, c) {
    if (c.state === 2) return true;
    if (c.state === 3) this.fail('java/lang/NoClassDefFoundError', c.name);
    if (c.state === 1) {
      if (c.by === t) return true;
      t.state = SLEEP;
      t.wake = 0;
      return false;
    }
    if (c.sup && c.sup.state !== 2 && !(c.sup.state === 1 && c.sup.by === t)) { this.ready(t, c.sup); return false; }
    var m = c.own['<clinit>()V'];
    if (!m) { c.state = 2; return true; }
    c.state = 1;
    c.by = t;
    this.push(t, m, new Array(m.maxLocals)).init = c;
    return false;
  };

  P.poke = function () {
    if (this.dead || this.posted) return;
    if (this.timer) { clearTimeout(this.timer); this.timer = null; }
    this.posted = true;
    this.channel.port2.postMessage(0);
  };

  /* One turn: about 10 ms of Java, then the page gets its chance. */
  P.turn = function () {
    if (this.dead) return;
    var start = performance.now(), busy = true, now;
    while (busy && !this.dead) {
      busy = false;
      now = performance.now();
      if (now - start > 10) { this.poke(); return; }
      for (var i = 0; i < this.threads.length && !this.dead; i++) {
        var t = this.threads[i];
        if (t.state === SLEEP && now >= t.wake) t.state = READY;
        else if (t.state === WAITING && t.wake && now >= t.wake) this.unwait(t);
        if (t.state === BLOCKED && !(t.on.m && t.on.m.owner)) {
          t.on.m = t.on.m || { owner: null, count: 0 };
          t.on.m.owner = t;
          t.on.m.count = t.depth;
          t.on = null;
          t.state = READY;
        }
        if (t.state === READY) {
          busy = true;
          this.run(t, 4000);
        }
        if (t.state === DONE) this.threads.splice(i--, 1);
      }
    }
    if (this.dead) return;
    var next = Infinity;
    this.threads.forEach(function (t) {
      if (t.state === READY || t.state === BLOCKED && !(t.on.m && t.on.m.owner)) next = 0;
      else if (t.state === SLEEP || t.state === WAITING && t.wake) next = Math.min(next, t.wake);
    });
    if (next === Infinity) return;
    var self = this, ms = next - performance.now();
    if (ms <= 1) { this.poke(); return; }
    if (this.timer) clearTimeout(this.timer);
    this.timer = setTimeout(function () { self.timer = null; self.turn(); }, Math.min(ms, 1 << 30));
  };

  /* notify, timeout or interrupt: it must get its lock back first */
  P.unwait = function (t) { t.state = BLOCKED; t.wake = 0; };

  P.stop = function () {
    this.dead = true;
    if (this.timer) clearTimeout(this.timer);
    this.channel.port1.onmessage = null;
    this.channel.port1.close();
    this.threads = [];
  };

  /* The result of a native that had to wait. */
  P.later = function (t, m, promise) {
    var self = this;
    t.state = PENDING;
    promise.then(function (v) {
      if (self.dead || t.state !== PENDING) return;
      var f = t.frames[t.frames.length - 1];
      if (m.ret !== 'V') { f.S[f.sp++] = v === true ? 1 : v === false ? 0 : v; if (m.ret === 'J' || m.ret === 'D') f.sp++; }
      t.state = READY;
      self.poke();
    }, function (e) {
      if (self.dead) return;
      console.error('J2ME', e);
      try { self.fail('java/lang/InternalError', String(e && e.message || e)); } catch (x) { t.toss = x; }
      t.state = READY;
      self.poke();
    });
  };

  /* Finds a handler, or ends the thread. */
  P.unwind = function (t, thrown) {
    var o = thrown.o;
    while (t.frames.length) {
      var f = t.frames[t.frames.length - 1], pc = f.pc;
      for (var i = 0; f.m.catches && i < f.m.catches.length; i++) {
        var h = f.m.catches[i];
        if (pc < h.from || pc >= h.to) continue;
        var type = h.type && this.load(h.type);
        if (h.type && !(type && this.fits(o.c, type))) continue;
        f.sp = 0;
        f.S[f.sp++] = o;
        f.pc = h.at;
        return;
      }
      if (f.lock && f.lock.m && f.lock.m.owner === t) this.leave(t, f.lock);
      if (f.init) {
        f.init.state = 3;
        if (!o.c.supers['java/lang/Error']) {
          var cause = o.c.name.replace(/\//g, '.');
          try { this.fail('java/lang/ExceptionInInitializerError', cause); }
          catch (e) { e.o.x = '\n\tcaused by ' + cause + (o.x || ''); o = e.o; }
        }
      }
      t.frames.pop();
      /* The caller already points past the call, except when it was <clinit>. */
      if (t.frames.length && !f.init) t.frames[t.frames.length - 1].pc--;
    }
    t.state = DONE;
    var m = this.get(o, 'message');
    this.host.log('uncaught ' + o.c.name.replace(/\//g, '.') + (m ? ': ' + m.s : '') + (o.x || ''));
  };

  P.run = function (t, budget) {
    this.current = t;
    var stop = this.executed + budget;
    while (t.state === READY && this.executed < stop && !this.dead) {
      try {
        if (t.toss) { var x = t.toss; t.toss = null; t.frames[t.frames.length - 1].pc--; throw x; }
        this.loop(t, stop);
      } catch (e) {
        if (!(e instanceof Thrown)) {
          if (this.dead) break;
          var what = e instanceof Damaged ? 'java/lang/LinkageError' : 'java/lang/InternalError';
          if (!(e instanceof Damaged)) console.error('J2ME', e);
          try { this.fail(what, String(e && e.message || e)); } catch (y) { e = y; }
        }
        this.unwind(t, e);
      }
    }
    this.current = null;
  };

  /* Constant pool entry -> class, field or method */
  P.cls = function (c, i) {
    var e = c.cp[i];
    return e.r || (e.r = this.need(c.cp[e.i]));
  };
  P.ref = function (c, i) {
    var e = c.cp[i], nt = c.cp[e.b];
    return { c: this.cls(c, e.a), name: c.cp[nt.a], desc: c.cp[nt.b] };
  };
  P.field = function (c, i, isStatic) {
    var r = this.ref(c, i), key = r.name + ':' + r.desc, self = this;
    var wide = r.desc === 'J' || r.desc === 'D';
    if (!isStatic) {
      if (!(key in r.c.fieldAt)) this.fail('java/lang/NoSuchFieldError', r.c.name + '.' + r.name);
      return { at: r.c.fieldAt[key], wide: wide };
    }
    function find(k) {
      for (; k; k = k.sup) {
        if (key in k.staticAt) return k;
        for (var i = 0; i < k.interfaces.length; i++) { var f = find(k.interfaces[i]); if (f) return f; }
      }
      return null;
    }
    var owner = find(r.c);
    if (!owner) self.fail('java/lang/NoSuchFieldError', r.c.name + '.' + r.name);
    return { c: owner, at: owner.staticAt[key], wide: wide };
  };
  P.method = function (c, i) {
    var r = this.ref(c, i), m = this.findMethod(r.c, r.name + r.desc);
    if (!m && r.c.elem === null && r.c.flags & INTERFACE) m = this.findMethod(this.need('java/lang/Object'), r.name + r.desc);
    if (!m) this.fail('java/lang/NoSuchMethodError', r.c.name.replace(/\//g, '.') + '.' + r.name + r.desc);
    return m;
  };

  function f2i(v) { return v !== v ? 0 : v >= 2147483647 ? 2147483647 : v <= -2147483648 ? -2147483648 : v | 0; }
  var LMAX = 9223372036854775807n, LMIN = -9223372036854775808n;
  function f2l(v) { return v !== v ? 0n : v >= 9223372036854775807 ? LMAX : v <= -9223372036854775808 ? LMIN : BigInt(Math.trunc(v)); }
  function cmp(a, b, nan) { return a > b ? 1 : a === b ? 0 : a < b ? -1 : nan; }
  function l64(v) { return BigInt.asIntN(64, v); }
  var fround = Math.fround, imul = Math.imul;

  P.npe = function () { this.fail('java/lang/NullPointerException'); };
  P.bounds = function (i, a) {
    if (!a) this.npe();
    this.fail('java/lang/ArrayIndexOutOfBoundsException', i + ' of ' + a.a.length);
  };
  P.divzero = function () { this.fail('java/lang/ArithmeticException', '/ by zero'); };

  /* Calls m with its arguments on f's stack. Returns true when the loop has to
     look at the thread again: a new frame, or it must wait. */
  P.call = function (t, f, m) {
    var n = m.slots, base = f.sp - n, S = f.S, i, after = f.pc;
    /* While the call itself can still fail, its own handlers must apply. */
    f.pc = after - 1;
    if (m.flags & NATIVE) {
      if (!m.fn) this.fail('java/lang/UnsatisfiedLinkError', m.c.name + '.' + m.key);
      var args = [], s = base;
      if (!(m.flags & STATIC)) args.push(S[s++]);
      for (i = 0; i < m.args.length; i++) { args.push(S[s]); s += m.args[i] === 'J' || m.args[i] === 'D' ? 2 : 1; }
      var locked = m.flags & SYNC ? args[0] : null;
      if (locked) this.fail('java/lang/InternalError', 'synchronized native');
      f.sp = base;
      var r = m.fn.apply(this, args);
      if (r === SWITCHED) return true;
      f.pc = after;
      if (r instanceof Later) { this.later(t, m, r.promise); return true; }
      if (m.ret !== 'V') {
        S[f.sp++] = r === true ? 1 : r === false ? 0 : r;
        if (m.ret === 'J' || m.ret === 'D') f.sp++;
      }
      return t.state !== READY;
    }
    var L = new Array(m.maxLocals);
    for (i = 0; i < n; i++) L[i] = S[base + i];
    f.sp = base;
    this.push(t, m, L);
    f.pc = after;
    return true;
  };

  P.loop = function (t, stop) {
    var f = t.frames[t.frames.length - 1], m = f.m, op = m.op, A = m.A, B = m.B, O = m.O, L = f.L, S = f.S;
    var pc = f.pc, sp = f.sp, count = 0, limit = stop - this.executed;
    var a, b, c, i, v, r;
    try {
      for (;;) {
        /* Only checked here, so a tight loop cannot freeze the page. */
        if (++count > limit) return;
        i = pc++;
        switch (op[i]) {
          case 0x00: break;
          case 0x01: S[sp++] = null; break;
          case 0x02: case 0x03: case 0x04: case 0x05: case 0x06: case 0x07: case 0x08: S[sp++] = op[i] - 3; break;
          case 0x09: S[sp] = 0n; sp += 2; break;
          case 0x0a: S[sp] = 1n; sp += 2; break;
          case 0x0b: case 0x0c: case 0x0d: S[sp++] = op[i] - 0x0b; break;
          case 0x0e: case 0x0f: S[sp] = op[i] - 0x0e; sp += 2; break;
          case 0x11: S[sp++] = A[i]; break;
          case 0x12: case 0x14:
            c = m.c.cp[A[i]];
            f.pc = i; f.sp = sp;
            v = c.t === 8 ? this.intern(m.c.cp[c.i]) : c.t === 7 ? this.classObject(this.cls(m.c, A[i])) : c.v;
            if (op[i] === 0x14) { S[sp] = v; sp += 2; }
            else { O[i] = v; op[i] = LDCQ; S[sp++] = v; }
            break;
          case LDCQ: S[sp++] = O[i]; break;
          case 0x15: S[sp++] = L[A[i]]; break;
          case 0x16: S[sp] = L[A[i]]; sp += 2; break;
          case 0x36: L[A[i]] = S[--sp]; break;
          case 0x37: sp -= 2; L[A[i]] = S[sp]; break;

          /* array loads; an out-of-range index gives undefined */
          case 0x2e: case 0x30: case 0x32: case 0x33: case 0x34: case 0x35:
            b = S[--sp]; a = S[sp - 1];
            if (a === null || (v = a.a[b]) === undefined) { f.pc = i; this.bounds(b, a); }
            S[sp - 1] = v; break;
          case 0x2f: case 0x31:
            b = S[--sp]; a = S[sp - 1];
            if (a === null || (v = a.a[b]) === undefined) { f.pc = i; this.bounds(b, a); }
            S[sp - 1] = v; sp++; break;
          case 0x4f: case 0x51: case 0x54: case 0x55: case 0x56:
            v = S[--sp]; b = S[--sp]; a = S[--sp];
            if (a === null || b < 0 || b >= a.a.length) { f.pc = i; this.bounds(b, a); }
            a.a[b] = v; break;
          case 0x53:
            v = S[--sp]; b = S[--sp]; a = S[--sp];
            if (a === null || b < 0 || b >= a.a.length) { f.pc = i; this.bounds(b, a); }
            if (v !== null && a.c.elem && v.c !== a.c.elem && !this.fits(v.c, a.c.elem)) {
              f.pc = i; this.fail('java/lang/ArrayStoreException', v.c.name);
            }
            a.a[b] = v; break;
          case 0x50: case 0x52:
            sp -= 2; v = S[sp]; b = S[--sp]; a = S[--sp];
            if (a === null || b < 0 || b >= a.a.length) { f.pc = i; this.bounds(b, a); }
            a.a[b] = v; break;

          case 0x57: sp--; break;
          case 0x58: sp -= 2; break;
          case 0x59: S[sp] = S[sp - 1]; sp++; break;
          case 0x5a: v = S[sp - 1]; S[sp] = v; S[sp - 1] = S[sp - 2]; S[sp - 2] = v; sp++; break;
          case 0x5b: v = S[sp - 1]; S[sp] = v; S[sp - 1] = S[sp - 2]; S[sp - 2] = S[sp - 3]; S[sp - 3] = v; sp++; break;
          case 0x5c: S[sp] = S[sp - 2]; S[sp + 1] = S[sp - 1]; sp += 2; break;
          case 0x5d: a = S[sp - 2]; b = S[sp - 1]; S[sp + 1] = b; S[sp] = a; S[sp - 1] = S[sp - 3]; S[sp - 2] = b; S[sp - 3] = a; sp += 2; break;
          case 0x5e: a = S[sp - 2]; b = S[sp - 1]; S[sp + 1] = b; S[sp] = a; S[sp - 1] = S[sp - 3]; S[sp - 2] = S[sp - 4]; S[sp - 3] = b; S[sp - 4] = a; sp += 2; break;
          case 0x5f: v = S[sp - 1]; S[sp - 1] = S[sp - 2]; S[sp - 2] = v; break;

          case 0x60: b = S[--sp]; S[sp - 1] = S[sp - 1] + b | 0; break;
          case 0x64: b = S[--sp]; S[sp - 1] = S[sp - 1] - b | 0; break;
          case 0x68: b = S[--sp]; S[sp - 1] = imul(S[sp - 1], b); break;
          case 0x6c: b = S[--sp]; if (b === 0) { f.pc = i; this.divzero(); } S[sp - 1] = S[sp - 1] / b | 0; break;
          case 0x70: b = S[--sp]; if (b === 0) { f.pc = i; this.divzero(); } S[sp - 1] = S[sp - 1] % b | 0; break;
          case 0x74: S[sp - 1] = -S[sp - 1] | 0; break;
          case 0x78: b = S[--sp]; S[sp - 1] = S[sp - 1] << b; break;
          case 0x7a: b = S[--sp]; S[sp - 1] = S[sp - 1] >> b; break;
          case 0x7c: b = S[--sp]; S[sp - 1] = S[sp - 1] >>> b | 0; break;
          case 0x7e: b = S[--sp]; S[sp - 1] = S[sp - 1] & b; break;
          case 0x80: b = S[--sp]; S[sp - 1] = S[sp - 1] | b; break;
          case 0x82: b = S[--sp]; S[sp - 1] = S[sp - 1] ^ b; break;
          case 0x84: L[A[i]] = L[A[i]] + B[i] | 0; break;

          case 0x61: sp -= 2; S[sp - 2] = l64(S[sp - 2] + S[sp]); break;
          case 0x65: sp -= 2; S[sp - 2] = l64(S[sp - 2] - S[sp]); break;
          case 0x69: sp -= 2; S[sp - 2] = l64(S[sp - 2] * S[sp]); break;
          case 0x6d: sp -= 2; if (S[sp] === 0n) { f.pc = i; this.divzero(); } S[sp - 2] = l64(S[sp - 2] / S[sp]); break;
          case 0x71: sp -= 2; if (S[sp] === 0n) { f.pc = i; this.divzero(); } S[sp - 2] = S[sp - 2] % S[sp]; break;
          case 0x75: S[sp - 2] = l64(-S[sp - 2]); break;
          case 0x79: b = S[--sp]; S[sp - 2] = l64(S[sp - 2] << BigInt(b & 63)); break;
          case 0x7b: b = S[--sp]; S[sp - 2] = S[sp - 2] >> BigInt(b & 63); break;
          case 0x7d: b = S[--sp]; S[sp - 2] = l64(BigInt.asUintN(64, S[sp - 2]) >> BigInt(b & 63)); break;
          case 0x7f: sp -= 2; S[sp - 2] = S[sp - 2] & S[sp]; break;
          case 0x81: sp -= 2; S[sp - 2] = S[sp - 2] | S[sp]; break;
          case 0x83: sp -= 2; S[sp - 2] = S[sp - 2] ^ S[sp]; break;

          case 0x62: b = S[--sp]; S[sp - 1] = fround(S[sp - 1] + b); break;
          case 0x66: b = S[--sp]; S[sp - 1] = fround(S[sp - 1] - b); break;
          case 0x6a: b = S[--sp]; S[sp - 1] = fround(S[sp - 1] * b); break;
          case 0x6e: b = S[--sp]; S[sp - 1] = fround(S[sp - 1] / b); break;
          case 0x72: b = S[--sp]; S[sp - 1] = fround(S[sp - 1] % b); break;
          case 0x76: S[sp - 1] = -S[sp - 1]; break;
          case 0x63: sp -= 2; S[sp - 2] = S[sp - 2] + S[sp]; break;
          case 0x67: sp -= 2; S[sp - 2] = S[sp - 2] - S[sp]; break;
          case 0x6b: sp -= 2; S[sp - 2] = S[sp - 2] * S[sp]; break;
          case 0x6f: sp -= 2; S[sp - 2] = S[sp - 2] / S[sp]; break;
          case 0x73: sp -= 2; S[sp - 2] = S[sp - 2] % S[sp]; break;
          case 0x77: S[sp - 2] = -S[sp - 2]; break;

          case 0x85: S[sp - 1] = BigInt(S[sp - 1]); sp++; break;
          case 0x86: S[sp - 1] = fround(S[sp - 1]); break;
          case 0x87: case 0x8d: sp++; break;
          case 0x88: sp--; S[sp - 1] = Number(BigInt.asIntN(32, S[sp - 1])); break;
          case 0x89: sp--; S[sp - 1] = fround(Number(S[sp - 1])); break;
          case 0x8a: S[sp - 2] = Number(S[sp - 2]); break;
          case 0x8b: S[sp - 1] = f2i(S[sp - 1]); break;
          case 0x8c: S[sp - 1] = f2l(S[sp - 1]); sp++; break;
          case 0x8e: sp--; S[sp - 1] = f2i(S[sp - 1]); break;
          case 0x8f: S[sp - 2] = f2l(S[sp - 2]); break;
          case 0x90: sp--; S[sp - 1] = fround(S[sp - 1]); break;
          case 0x91: S[sp - 1] = S[sp - 1] << 24 >> 24; break;
          case 0x92: S[sp - 1] = S[sp - 1] & 0xffff; break;
          case 0x93: S[sp - 1] = S[sp - 1] << 16 >> 16; break;

          case 0x94: sp -= 3; S[sp - 1] = cmp(S[sp - 1], S[sp + 1], 0); break;
          case 0x95: b = S[--sp]; S[sp - 1] = cmp(S[sp - 1], b, -1); break;
          case 0x96: b = S[--sp]; S[sp - 1] = cmp(S[sp - 1], b, 1); break;
          case 0x97: sp -= 3; S[sp - 1] = cmp(S[sp - 1], S[sp + 1], -1); break;
          case 0x98: sp -= 3; S[sp - 1] = cmp(S[sp - 1], S[sp + 1], 1); break;

          case 0x99: if (S[--sp] === 0) pc = A[i]; break;
          case 0x9a: if (S[--sp] !== 0) pc = A[i]; break;
          case 0x9b: if (S[--sp] < 0) pc = A[i]; break;
          case 0x9c: if (S[--sp] >= 0) pc = A[i]; break;
          case 0x9d: if (S[--sp] > 0) pc = A[i]; break;
          case 0x9e: if (S[--sp] <= 0) pc = A[i]; break;
          case 0x9f: case 0xa5: sp -= 2; if (S[sp] === S[sp + 1]) pc = A[i]; break;
          case 0xa0: case 0xa6: sp -= 2; if (S[sp] !== S[sp + 1]) pc = A[i]; break;
          case 0xa1: sp -= 2; if (S[sp] < S[sp + 1]) pc = A[i]; break;
          case 0xa2: sp -= 2; if (S[sp] >= S[sp + 1]) pc = A[i]; break;
          case 0xa3: sp -= 2; if (S[sp] > S[sp + 1]) pc = A[i]; break;
          case 0xa4: sp -= 2; if (S[sp] <= S[sp + 1]) pc = A[i]; break;
          case 0xa7: pc = A[i]; break;
          case 0xa8: S[sp++] = pc; pc = A[i]; break;
          case 0xa9: pc = L[A[i]]; break;
          case 0xaa: v = O[i][S[--sp] - B[i]]; pc = v === undefined ? A[i] : v; break;
          case 0xab: v = O[i].get(S[--sp]); pc = v === undefined ? A[i] : v; break;
          case 0xc6: if (S[--sp] === null) pc = A[i]; break;
          case 0xc7: if (S[--sp] !== null) pc = A[i]; break;

          case 0xac: case 0xad: case 0xae: case 0xaf: case 0xb0: case 0xb1:
            if (f.lock) { f.pc = i; this.leave(t, f.lock); }
            if (f.init) f.init.state = 2;
            v = undefined;
            r = op[i] === 0xad || op[i] === 0xaf ? 2 : op[i] === 0xb1 ? 0 : 1;
            if (r) v = S[sp - r];
            t.frames.pop();
            if (!t.frames.length) { t.state = DONE; f = null; return; }
            f = t.frames[t.frames.length - 1];
            m = f.m; op = m.op; A = m.A; B = m.B; O = m.O; L = f.L; S = f.S;
            pc = f.pc; sp = f.sp;
            if (r) { S[sp] = v; sp += r; }
            break;

          case 0xb2: case 0xb3:
            f.pc = i; f.sp = sp;
            r = O[i] || (O[i] = this.field(m.c, A[i], true));
            if (!this.ready(t, r.c)) { pc = i; return; }
            B[i] = r.at;
            /* Only once <clinit> is over: other threads must wait for it. */
            if (r.c.state !== 2) {
              if (op[i] === 0xb2) { S[sp] = r.c.statics[r.at]; sp += r.wide ? 2 : 1; }
              else { sp -= r.wide ? 2 : 1; r.c.statics[r.at] = S[sp]; }
              break;
            }
            O[i] = r.c.statics;
            op[i] = op[i] === 0xb2 ? r.wide ? GETS2 : GETS : r.wide ? PUTS2 : PUTS;
            pc = i;
            break;
          case GETS: S[sp++] = O[i][B[i]]; break;
          case GETS2: S[sp] = O[i][B[i]]; sp += 2; break;
          case PUTS: O[i][B[i]] = S[--sp]; break;
          case PUTS2: sp -= 2; O[i][B[i]] = S[sp]; break;

          case 0xb4: case 0xb5:
            f.pc = i; f.sp = sp;
            r = this.field(m.c, A[i], false);
            B[i] = r.at;
            op[i] = op[i] === 0xb4 ? r.wide ? GETF2 : GETF : r.wide ? PUTF2 : PUTF;
            pc = i;
            break;
          case GETF: a = S[sp - 1]; if (a === null) { f.pc = i; this.npe(); } S[sp - 1] = a.f[B[i]]; break;
          case GETF2: a = S[sp - 1]; if (a === null) { f.pc = i; this.npe(); } S[sp - 1] = a.f[B[i]]; sp++; break;
          case PUTF: v = S[--sp]; a = S[--sp]; if (a === null) { f.pc = i; this.npe(); } a.f[B[i]] = v; break;
          case PUTF2: sp -= 2; v = S[sp]; a = S[--sp]; if (a === null) { f.pc = i; this.npe(); } a.f[B[i]] = v; break;

          case 0xb8:
            f.pc = i; f.sp = sp;
            r = this.method(m.c, A[i]);
            if (!this.ready(t, r.c)) { pc = i; return; }
            if (r.c.state === 2) { O[i] = r; op[i] = INVS; pc = i; break; }
            f.pc = pc;
            if (this.call(t, f, r)) { f = null; return; }
            sp = f.sp;
            break;
          case INVS:
            f.pc = pc; f.sp = sp;
            if (this.call(t, f, O[i])) { f = null; return; }
            sp = f.sp;
            break;
          case 0xb7:
            f.pc = i; f.sp = sp;
            r = this.method(m.c, A[i]);
            /* super.method(): the nearest one above this class */
            if (r.name[0] !== '<' && r.c !== m.c && m.c.supers[r.c.name] && m.c.sup) r = this.findMethod(m.c.sup, r.key) || r;
            O[i] = r; op[i] = INVX; pc = i;
            break;
          case INVX:
            r = O[i];
            if (S[sp - r.slots] === null) { f.pc = i; this.npe(); }
            f.pc = pc; f.sp = sp;
            if (this.call(t, f, r)) { f = null; return; }
            sp = f.sp;
            break;
          case 0xb6: case 0xb9:
            f.pc = i; f.sp = sp;
            r = this.method(m.c, A[i]);
            O[i] = { key: r.key, slots: r.slots, c: null, m: null, self: r };
            op[i] = INVV; pc = i;
            break;
          case INVV:
            r = O[i];
            a = S[sp - r.slots];
            if (a === null) { f.pc = i; this.npe(); }
            if (a.c !== r.c) {
              f.pc = i; f.sp = sp;
              /* private methods are not in the table */
              v = r.self.flags & 2 ? r.self : a.c.vt[r.key] || this.findMethod(a.c, r.key);
              if (!v) this.fail('java/lang/AbstractMethodError', a.c.name + '.' + r.key);
              r.c = a.c; r.m = v;
            }
            f.pc = pc; f.sp = sp;
            if (this.call(t, f, r.m)) { f = null; return; }
            sp = f.sp;
            break;

          case 0xbb:
            f.pc = i; f.sp = sp;
            c = this.cls(m.c, A[i]);
            if (c.flags & (ABSTRACT | INTERFACE)) this.fail('java/lang/IncompatibleClassChangeError', c.name);
            if (!this.ready(t, c)) { pc = i; return; }
            if (c.state === 2) { O[i] = c; op[i] = NEWQ; }
            S[sp++] = this.make(c);
            break;
          case NEWQ: S[sp++] = this.make(O[i]); break;
          case 0xbc: f.pc = i; S[sp - 1] = this.array(NEWARRAY[A[i]], S[sp - 1]); break;
          case 0xbd:
            f.pc = i; f.sp = sp;
            if (!O[i]) { c = this.cls(m.c, A[i]).name; O[i] = c[0] === '[' ? '[' + c : '[L' + c + ';'; }
            S[sp - 1] = this.array(O[i], S[sp - 1]);
            break;
          case 0xbe: a = S[sp - 1]; if (a === null) { f.pc = i; this.npe(); } S[sp - 1] = a.a.length; break;
          case 0xbf:
            f.pc = i; f.sp = sp;
            a = S[sp - 1];
            if (a === null) this.npe();
            throw new Thrown(a);
          case 0xc0: case 0xc1:
            a = S[sp - 1];
            if (!O[i]) { f.pc = i; f.sp = sp; O[i] = this.cls(m.c, A[i]); }
            r = a !== null && (a.c === O[i] || this.fits(a.c, O[i]));
            if (op[i] === 0xc1) S[sp - 1] = r ? 1 : 0;
            else if (a !== null && !r) {
              f.pc = i;
              this.fail('java/lang/ClassCastException', a.c.name.replace(/\//g, '.') + ' is not a ' + O[i].name.replace(/\//g, '.'));
            }
            break;
          case 0xc2:
            a = S[--sp];
            if (a === null) { f.pc = i; this.npe(); }
            f.pc = pc; f.sp = sp;
            if (!this.enter(t, a)) return;
            break;
          case 0xc3:
            a = S[--sp];
            f.pc = i; f.sp = sp;
            if (a === null) this.npe();
            this.leave(t, a);
            break;
          case 0xc5:
            f.pc = i; f.sp = sp;
            c = this.cls(m.c, A[i]);
            b = B[i];
            sp -= b;
            S[sp] = this.multi(c.name, S.slice(sp, sp + b));
            sp++;
            break;
          default:
            f.pc = i;
            this.fail('java/lang/InternalError', 'unknown instruction ' + op[i]);
        }
      }
    } catch (e) {
      f = null;
      throw e;
    } finally {
      this.executed += count;
      if (f) { f.pc = pc; f.sp = sp; }
    }
  };

  P.multi = function (name, dims) {
    for (var i = 0; i < dims.length; i++) if (dims[i] < 0) this.fail('java/lang/NegativeArraySizeException', String(dims[i]));
    var o = this.array(name, dims[0]);
    if (dims.length > 1) for (i = 0; i < dims[0]; i++) o.a[i] = this.multi(name.slice(1), dims.slice(1));
    return o;
  };

  /* ---------------- natives: java.* ---------------- */
  var NATIVES = Object.create(null);
  function natives(cls, table) { for (var k in table) NATIVES[cls + '.' + k] = table[k]; }
  var S1 = 'Ljava/lang/String;', O1 = 'Ljava/lang/Object;', C1 = 'Ljava/lang/Class;';

  function javaDouble(v, digits) {
    if (v !== v) return 'NaN';
    if (v === Infinity || v === -Infinity) return v > 0 ? 'Infinity' : '-Infinity';
    if (v === 0) return 1 / v < 0 ? '-0.0' : '0.0';
    var parts = /^(-?)(\d)(?:\.(\d+))?e([+-]\d+)$/.exec(digits), d = parts[2] + (parts[3] || ''), x = +parts[4];
    if (x >= -3 && x < 7) {
      if (x < 0) return parts[1] + '0.' + '0'.repeat(-x - 1) + d;
      while (d.length < x + 2) d += '0';
      return parts[1] + d.slice(0, x + 1) + '.' + d.slice(x + 1);
    }
    return parts[1] + d[0] + '.' + (d.slice(1) || '0') + 'E' + x;
  }
  function doubleText(v) { return javaDouble(v, isFinite(v) ? v.toExponential() : ''); }
  function floatText(v) {
    if (!isFinite(v)) return javaDouble(v, '');
    /* the shortest text that still means this float */
    for (var n = 0; n < 9; n++) { var s = v.toExponential(n); if (fround(+s) === v) return javaDouble(v, s.replace(/\.?0*e/, 'e')); }
    return doubleText(v);
  }

  function charset(enc) {
    if (!enc) return 'latin1';
    var s = enc.s.toUpperCase().replace(/[-_]/g, '');
    if (s === 'UTF8') return 'utf-8';
    if (s === 'ISO88591' || s === 'USASCII' || s === 'ASCII' || s === 'LATIN1') return 'latin1';
    if (s === 'UTF16BE' || s === 'UCS2' || s === 'ISO10646UCS2') return 'utf-16be';
    if (s === 'UTF16LE') return 'utf-16le';
    if (s === 'UTF16' || s === 'UNICODE') return 'utf-16be';
    if (s === 'WINDOWS1251' || s === 'CP1251') return 'windows-1251';
    if (s === 'WINDOWS1252' || s === 'CP1252') return 'latin1';
    return null;
  }

  natives('java/lang/Object', {
    ['getClass()' + C1]: function (o) { return this.classObject(o.c); },
    'hashCode()I': hash,
    ['clone()' + O1]: function (o) { var n = new Obj(o.c); if (o.a) n.a = o.a.slice(); else n.f = o.f.slice(); return n; },
    'wait(J)V': function (o, ms) {
      var t = this.current;
      if (!o.m || o.m.owner !== t) this.fail('java/lang/IllegalMonitorStateException');
      if (ms < 0n) this.fail('java/lang/IllegalArgumentException');
      if (t.interrupted) { t.interrupted = false; this.fail('java/lang/InterruptedException'); }
      t.state = WAITING;
      t.on = o;
      t.depth = o.m.count;
      t.wake = ms > 0n ? performance.now() + Number(ms) : 0;
      o.m.owner = null;
      o.m.count = 0;
    },
    'notify()V': function (o) {
      if (!o.m || o.m.owner !== this.current) this.fail('java/lang/IllegalMonitorStateException');
      for (var i = 0; i < this.threads.length; i++) {
        var t = this.threads[i];
        if (t.state === WAITING && t.on === o) { this.unwait(t); return; }
      }
    },
    'notifyAll()V': function (o) {
      if (!o.m || o.m.owner !== this.current) this.fail('java/lang/IllegalMonitorStateException');
      for (var i = 0; i < this.threads.length; i++) if (this.threads[i].state === WAITING && this.threads[i].on === o) this.unwait(this.threads[i]);
    }
  });

  natives('java/lang/Throwable', {
    'fill()V': function (o) { o.x = this.trace(1); },
    ['trace()' + S1]: function (o) { return this.str(o.x || ''); }
  });

  natives('java/lang/Class', {
    ['forName(' + S1 + ')' + C1]: function (name) {
      if (!name) this.npe();
      var c = this.load(name.s.replace(/\./g, '/'));
      if (!c) this.fail('java/lang/ClassNotFoundException', name.s);
      return this.classObject(c);
    },
    ['getName()' + S1]: function (o) { return this.str(o.x.name.replace(/\//g, '.')); },
    ['isInstance(' + O1 + ')Z']: function (c, o) { return o !== null && this.fits(o.c, c.x); },
    ['isAssignableFrom(' + C1 + ')Z']: function (c, d) { return this.fits(d.x, c.x); },
    'isInterface()Z': function (c) { return !!(c.x.flags & INTERFACE); },
    'isArray()Z': function (c) { return c.x.name[0] === '['; },
    'desiredAssertionStatus()Z': function () { return false; },
    ['newInstance()' + O1]: function (o) {
      var c = o.x, t = this.current, f = t.frames[t.frames.length - 1], m = c.own && c.own['<init>()V'];
      if (c.flags & (ABSTRACT | INTERFACE) || !m) this.fail('java/lang/InstantiationException', c.name);
      if (!this.ready(t, c)) {
        /* run <clinit>, then this call again */
        f.S[f.sp++] = o;
        return SWITCHED;
      }
      var n = this.make(c), L = new Array(m.maxLocals);
      L[0] = n;
      f.S[f.sp++] = n;
      this.push(t, m, L);
      f.pc++;
      return SWITCHED;
    },
    ['resource(' + S1 + ')[B']: function (c, name) {
      if (!name) this.npe();
      var path = name.s;
      if (path[0] === '/') path = path.replace(/^\/+/, '');
      else if (!c.x.lib && c.x.name.indexOf('/') > 0) path = c.x.name.replace(/[^\/]*$/, '') + path;
      var f = this.files[path];
      if (!f || /\.class$/.test(path)) return null;
      var b = f();
      return this.wrap('[B', new Int8Array(b.buffer, b.byteOffset, b.length));
    }
  });

  function span(vm, n, off, len) { if (off < 0 || len < 0 || off + len > n) vm.fail('java/lang/StringIndexOutOfBoundsException', off + ', ' + len + ' of ' + n); }

  natives('java/lang/String', {
    ['set(' + S1 + ')V']: function (o, s) { if (!s) this.npe(); o.s = s.s; },
    'chars([CII)V': function (o, c, off, n) {
      if (!c) this.npe();
      span(this, c.a.length, off, n);
      var s = '';
      for (var i = off; i < off + n; i += 8192) s += String.fromCharCode.apply(null, c.a.subarray(i, Math.min(off + n, i + 8192)));
      o.s = s;
    },
    ['bytes([BII' + S1 + ')Z']: function (o, b, off, n, enc) {
      if (!b) this.npe();
      span(this, b.a.length, off, n);
      var e = charset(enc);
      if (!e) return false;
      var u = new Uint8Array(b.a.buffer, b.a.byteOffset + off, n);
      o.s = e === 'latin1' ? latin1(u) : new TextDecoder(e).decode(u);
      return true;
    },
    ['encode(' + S1 + ')[B']: function (o, enc) {
      var e = charset(enc), s = o.s, out, i;
      if (!e) return null;
      if (e === 'utf-8') { out = new TextEncoder().encode(s); return this.wrap('[B', new Int8Array(out.buffer, 0, out.length)); }
      if (e === 'latin1') {
        out = new Int8Array(s.length);
        for (i = 0; i < s.length; i++) out[i] = s.charCodeAt(i) < 256 ? s.charCodeAt(i) : 63;
        return this.wrap('[B', out);
      }
      if (e === 'windows-1251') return null;
      out = new Int8Array(s.length * 2);
      for (i = 0; i < s.length; i++) { var hi = e === 'utf-16be' ? 0 : 1; out[2 * i + hi] = s.charCodeAt(i) >> 8; out[2 * i + 1 - hi] = s.charCodeAt(i); }
      return this.wrap('[B', out);
    },
    'length()I': function (o) { return o.s.length; },
    'charAt(I)C': function (o, i) { if (i < 0 || i >= o.s.length) this.fail('java/lang/StringIndexOutOfBoundsException', i + ' of ' + o.s.length); return o.s.charCodeAt(i); },
    'hashCode()I': function (o) {
      if (o.x === null) { var h = 0, s = o.s; for (var i = 0; i < s.length; i++) h = imul(h, 31) + s.charCodeAt(i) | 0; o.x = h; }
      return o.x;
    },
    ['equals(' + O1 + ')Z']: function (o, p) { return p !== null && p.c === o.c && p.s === o.s; },
    ['equalsIgnoreCase(' + S1 + ')Z']: function (o, p) { return p !== null && p.s.toLowerCase() === o.s.toLowerCase(); },
    ['compareTo(' + S1 + ')I']: function (o, p) {
      if (!p) this.npe();
      var a = o.s, b = p.s, n = Math.min(a.length, b.length);
      for (var i = 0; i < n; i++) if (a.charCodeAt(i) !== b.charCodeAt(i)) return a.charCodeAt(i) - b.charCodeAt(i);
      return a.length - b.length;
    },
    ['startsWith(' + S1 + 'I)Z']: function (o, p, at) { if (!p) this.npe(); return at >= 0 && o.s.substr(at, p.s.length) === p.s && at + p.s.length <= o.s.length; },
    ['endsWith(' + S1 + ')Z']: function (o, p) { if (!p) this.npe(); return o.s.endsWith(p.s); },
    'indexOf(II)I': function (o, c, at) { return c > 65535 ? -1 : o.s.indexOf(String.fromCharCode(c), at); },
    ['indexOf(' + S1 + 'I)I']: function (o, p, at) { if (!p) this.npe(); return o.s.indexOf(p.s, at); },
    'lastIndexOf(II)I': function (o, c, at) { return at < 0 ? -1 : o.s.lastIndexOf(String.fromCharCode(c), at); },
    ['substring(II)' + S1]: function (o, a, b) {
      if (a < 0 || b > o.s.length || a > b) this.fail('java/lang/StringIndexOutOfBoundsException', a + ' to ' + b + ' of ' + o.s.length);
      return this.str(o.s.slice(a, b));
    },
    ['concat(' + S1 + ')' + S1]: function (o, p) { if (!p) this.npe(); return this.str(o.s + p.s); },
    ['replace(CC)' + S1]: function (o, a, b) { return this.str(o.s.split(String.fromCharCode(a)).join(String.fromCharCode(b))); },
    ['toLowerCase()' + S1]: function (o) { return this.str(o.s.toLowerCase()); },
    ['toUpperCase()' + S1]: function (o) { return this.str(o.s.toUpperCase()); },
    ['trim()' + S1]: function (o) { return this.str(o.s.replace(/^[\0- ]+|[\0- ]+$/g, '')); },
    ['intern()' + S1]: function (o) { return this.intern(o.s); },
    'toCharArray()[C': function (o) { var a = new Uint16Array(o.s.length); for (var i = 0; i < a.length; i++) a[i] = o.s.charCodeAt(i); return this.wrap('[C', a); },
    ['valueOf(C)' + S1]: function (c) { return this.str(String.fromCharCode(c)); },
    ['valueOf(I)' + S1]: function (i) { return this.str(String(i)); },
    ['valueOf(J)' + S1]: function (l) { return this.str(String(l)); },
    ['valueOf(F)' + S1]: function (v) { return this.str(floatText(v)); },
    ['valueOf(D)' + S1]: function (v) { return this.str(doubleText(v)); }
  });

  natives('java/lang/TextBuffer', {
    ['set(' + S1 + ')V']: function (o, s) { if (!s) this.npe(); o.s = s.s; },
    ['add(' + S1 + ')V']: function (o, s) { o.s += s.s; },
    'addChar(C)V': function (o, c) { o.s += String.fromCharCode(c); },
    ['put(I' + S1 + ')V']: function (o, at, s) { if (at < 0 || at > o.s.length) this.fail('java/lang/StringIndexOutOfBoundsException', String(at)); o.s = o.s.slice(0, at) + s.s + o.s.slice(at); },
    'cut(II)V': function (o, a, b) { if (a < 0 || a > o.s.length || a > b) this.fail('java/lang/StringIndexOutOfBoundsException', String(a)); o.s = o.s.slice(0, a) + o.s.slice(b); },
    'turn()V': function (o) { o.s = o.s.split('').reverse().join(''); },
    'length()I': function (o) { return o.s.length; },
    'capacity()I': function (o) { return o.s.length + 16; },
    'charAt(I)C': function (o, i) { if (i < 0 || i >= o.s.length) this.fail('java/lang/StringIndexOutOfBoundsException', String(i)); return o.s.charCodeAt(i); },
    'setCharAt(IC)V': function (o, i, c) { if (i < 0 || i >= o.s.length) this.fail('java/lang/StringIndexOutOfBoundsException', String(i)); o.s = o.s.slice(0, i) + String.fromCharCode(c) + o.s.slice(i + 1); },
    'setLength(I)V': function (o, n) { if (n < 0) this.fail('java/lang/StringIndexOutOfBoundsException', String(n)); o.s = n <= o.s.length ? o.s.slice(0, n) : o.s + '\0'.repeat(n - o.s.length); },
    ['toString()' + S1]: function (o) { return this.str(o.s); }
  });

  natives('java/lang/Math', {
    'abs(F)F': Math.abs, 'abs(D)D': Math.abs, 'max(FF)F': Math.max, 'max(DD)D': Math.max, 'min(FF)F': Math.min, 'min(DD)D': Math.min,
    'sin(D)D': Math.sin, 'cos(D)D': Math.cos, 'tan(D)D': Math.tan, 'sqrt(D)D': Math.sqrt, 'ceil(D)D': Math.ceil, 'floor(D)D': Math.floor
  });
  var bitsView = new DataView(new ArrayBuffer(8));
  natives('java/lang/Float', {
    'floatToIntBits(F)I': function (v) { bitsView.setFloat32(0, v); return bitsView.getInt32(0); },
    'intBitsToFloat(I)F': function (v) { bitsView.setInt32(0, v); return bitsView.getFloat32(0); }
  });
  natives('java/lang/Double', {
    'doubleToLongBits(D)J': function (v) { bitsView.setFloat64(0, v); return bitsView.getBigInt64(0); },
    'longBitsToDouble(J)D': function (v) { bitsView.setBigInt64(0, v); return bitsView.getFloat64(0); },
    ['number(' + S1 + ')Z']: function (s) { return /^[+-]?(\d+\.?\d*|\.\d+)([eE][+-]?\d+)?[fFdD]?$|^[+-]?(NaN|Infinity)$/.test(s.s); },
    ['parse(' + S1 + ')D']: function (s) { return Number(s.s.replace(/[fFdD]$/, '')); }
  });
  natives('java/lang/Long', { ['toString(JI)' + S1]: function (l, radix) { return this.str(l.toString(radix)); } });

  natives('java/lang/System', {
    'currentTimeMillis()J': function () { return BigInt(Date.now()); },
    ['identityHashCode(' + O1 + ')I']: function (o) { return o ? hash(o) : 0; },
    ['arraycopy(' + O1 + 'I' + O1 + 'II)V']: function (s, at, d, to, n) {
      if (!s || !d) this.npe();
      if (!s.a || !d.a || s.c.make !== d.c.make) this.fail('java/lang/ArrayStoreException');
      if (at < 0 || to < 0 || n < 0 || at + n > s.a.length || to + n > d.a.length) this.fail('java/lang/ArrayIndexOutOfBoundsException', at + ', ' + to + ', ' + n);
      var i;
      if (s.c.make) d.a.set(s.a.subarray(at, at + n), to);
      else if (s === d && at < to) for (i = n - 1; i >= 0; i--) d.a[to + i] = s.a[at + i];
      else for (i = 0; i < n; i++) d.a[to + i] = s.a[at + i];
    },
    ['getProperty(' + S1 + ')' + S1]: function (name) {
      if (!name) this.npe();
      var known = {
        'microedition.platform': 'Nokia6233/05.10', 'microedition.encoding': 'ISO-8859-1', 'microedition.configuration': 'CLDC-1.1',
        'microedition.profiles': 'MIDP-2.0', 'microedition.locale': 'en-US', 'microedition.media.version': '1.1',
        'supports.mixing': 'true', 'supports.audio.capture': 'false', 'supports.video.capture': 'false'
      };
      return Object.prototype.hasOwnProperty.call(known, name.s) ? this.str(known[name.s]) : null;
    }
  });

  natives('java/lang/Thread', {
    'start0()V': function (o) { this.spawn(o, this.need('java/lang/Thread').own['entry()V'], [o]); },
    'currentThread()Ljava/lang/Thread;': function () { return this.current.obj; },
    'yield()V': function () { var t = this.current; t.state = SLEEP; t.wake = 0; },
    'sleep(J)V': function (ms) {
      var t = this.current;
      if (ms < 0n) this.fail('java/lang/IllegalArgumentException');
      if (t.interrupted) { t.interrupted = false; this.fail('java/lang/InterruptedException'); }
      t.state = SLEEP;
      t.wake = performance.now() + Number(ms);
    },
    'activeCount()I': function () { return this.threads.length; },
    'interrupt()V': function (o) {
      var t = this.threads.filter(function (t) { return t.obj === o; })[0];
      if (!t) return;
      if (t.state !== SLEEP && t.state !== WAITING) { t.interrupted = true; return; }
      try { this.fail('java/lang/InterruptedException'); } catch (e) { t.toss = e; }
      if (t.state === WAITING) this.unwait(t); else t.wake = 0;
    }
  });
  natives('quant/Log', { ['write(' + S1 + ')V']: function (s) { this.host.log(s.s); } });

  natives('java/io/DataInputStream', {
    ['decode([B)' + S1]: function (b) { return this.str(mutf8(new Uint8Array(b.a.buffer, b.a.byteOffset, b.a.length), 0, b.a.length)); }
  });
  natives('java/io/DataOutputStream', {
    ['encode(' + S1 + ')[B']: function (s) {
      var out = [];
      for (var i = 0; i < s.s.length; i++) {
        var c = s.s.charCodeAt(i);
        if (c && c < 0x80) out.push(c);
        else if (c < 0x800) out.push(0xc0 | c >> 6, 0x80 | c & 0x3f);
        else out.push(0xe0 | c >> 12, 0x80 | c >> 6 & 0x3f, 0x80 | c & 0x3f);
      }
      return this.wrap('[B', Int8Array.from(out));
    }
  });
  natives('java/util/Random', { 'fresh()J': function () { return BigInt(Date.now()) ^ BigInt(Math.floor(Math.random() * 0x7fffffff)) << 16n; } });
  natives('java/util/TimeZone', { 'localOffset(J)I': function (t) { return -new Date(Number(t)).getTimezoneOffset() * 60000; } });

  window.QuantJava = { Machine: Machine, Later: Later, Damaged: Damaged, natives: natives, unzip: unzip, manifest: manifest };
})();
