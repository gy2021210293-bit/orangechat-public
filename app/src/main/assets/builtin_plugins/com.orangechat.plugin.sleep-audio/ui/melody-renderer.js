(function () {
  'use strict';

  function midiNotes(bytes) {
    var p = 0, notes = [], tempo = 500000;
    function u16() { var v = bytes[p] * 256 + bytes[p + 1]; p += 2; return v; }
    function u32() { var v = ((bytes[p] << 24) | (bytes[p + 1] << 16) | (bytes[p + 2] << 8) | bytes[p + 3]) >>> 0; p += 4; return v; }
    function str(n) { var s = ''; while (n--) s += String.fromCharCode(bytes[p++]); return s; }
    function vlq() { var v = 0, b; do { b = bytes[p++]; v = (v << 7) | (b & 127); } while (b & 128); return v; }
    if (str(4) !== 'MThd') throw new Error('乐谱无法转换为 MIDI');
    u32(); u16(); var count = u16(); var division = u16() || 480;
    for (var t = 0; t < count; t++) {
      if (str(4) !== 'MTrk') throw new Error('乐谱 MIDI 轨道无效');
      var end = p + u32(), tick = 0, running = 0, active = {};
      while (p < end) {
        tick += vlq(); var status = bytes[p];
        if (status & 128) { running = status; p++; } else status = running;
        if (status === 255) {
          var meta = bytes[p++], len = vlq();
          if (meta === 81 && len === 3) tempo = (bytes[p] << 16) | (bytes[p + 1] << 8) | bytes[p + 2];
          p += len;
        } else {
          var kind = status & 240;
          if (kind === 144 || kind === 128) {
            var pitch = bytes[p++], vel = bytes[p++];
            if (kind === 144 && vel) active[pitch] = { tick: tick, velocity: vel };
            else if (active[pitch]) {
              notes.push({ note: pitch, velocity: active[pitch].velocity, start: active[pitch].tick, end: tick });
              delete active[pitch];
            }
          } else p += (kind === 192 || kind === 208) ? 1 : 2;
        }
      }
    }
    var sec = tempo / 1000000 / division;
    return notes.map(function (n) { return { note: n.note, velocity: n.velocity, time: n.start * sec, duration: Math.max(.07, (n.end - n.start) * sec) }; });
  }

  function encodeWav(samples, rate) {
    var out = new ArrayBuffer(44 + samples.length * 2), view = new DataView(out);
    function tag(offset, value) { for (var i = 0; i < value.length; i++) view.setUint8(offset + i, value.charCodeAt(i)); }
    tag(0, 'RIFF'); view.setUint32(4, 36 + samples.length * 2, true); tag(8, 'WAVE'); tag(12, 'fmt ');
    view.setUint32(16, 16, true); view.setUint16(20, 1, true); view.setUint16(22, 1, true);
    view.setUint32(24, rate, true); view.setUint32(28, rate * 2, true); view.setUint16(32, 2, true);
    view.setUint16(34, 16, true); tag(36, 'data'); view.setUint32(40, samples.length * 2, true);
    for (var s = 0; s < samples.length; s++) view.setInt16(44 + s * 2, Math.max(-32768, Math.min(32767, Math.round(samples[s] * 32767))), true);
    var binary = '', bytes = new Uint8Array(out), size = 8192;
    for (var at = 0; at < bytes.length; at += size) binary += String.fromCharCode.apply(null, bytes.subarray(at, Math.min(at + size, bytes.length)));
    return btoa(binary);
  }

  var decodedBanks = {};
  function loadMelodySamples() {
    if (typeof MELODY_SAMPLE_BANKS !== 'undefined') return Promise.resolve(true);
    return new Promise(function (resolve) {
      var script = document.createElement('script');
      script.src = '../../com.orangechat.plugin.pocket-melody/ui/js/instrument-samples.js';
      script.onload = function () { resolve(typeof MELODY_SAMPLE_BANKS !== 'undefined'); };
      script.onerror = function () { resolve(false); };
      document.head.appendChild(script);
    });
  }

  function sampleNote(track, note, start, duration, rate, instrument) {
    var bank = MELODY_SAMPLE_BANKS && MELODY_SAMPLE_BANKS[instrument];
    if (!bank || !bank.samples || !bank.samples.length) return false;
    var decoded = decodedBanks[instrument];
    if (!decoded) {
      decoded = bank.samples.map(function (entry) {
        var raw = atob(entry.pcm), pcm = new Float32Array(raw.length / 2);
        for (var i = 0; i < pcm.length; i++) {
          var value = raw.charCodeAt(i * 2) | (raw.charCodeAt(i * 2 + 1) << 8);
          pcm[i] = (value >= 32768 ? value - 65536 : value) / 32768;
        }
        return { note: entry.note, data: pcm };
      });
      decodedBanks[instrument] = decoded;
    }
    var closest = decoded[0];
    for (var s = 1; s < decoded.length; s++) if (Math.abs(decoded[s].note - note.note) < Math.abs(closest.note - note.note)) closest = decoded[s];
    var step = bank.sampleRate / rate * Math.pow(2, (note.note - closest.note) / 12);
    var offset = Math.floor(start * rate), release = instrument === 'piano' ? .24 : .14;
    var count = Math.min(track.length - offset, Math.floor((duration + release) * rate), Math.floor((closest.data.length - 1) / step));
    var gain = (instrument === 'piano' ? .85 : .65) * Math.sqrt((note.velocity || 85) / 100);
    for (var n = 0; n < count; n++) {
      var pos = n * step, index = Math.floor(pos), frac = pos - index;
      var value = closest.data[index] * (1 - frac) + closest.data[index + 1] * frac, t = n / rate;
      var envelope = Math.min(1, n / (rate * .001));
      if (t > duration) envelope *= Math.exp(-(t - duration) / (release / 5));
      envelope *= Math.min(1, (count - n - 1) / (rate * .015));
      track[offset + n] += value * gain * envelope;
    }
    return true;
  }

  window.renderRadioMelodyWav = async function (abc, instrument) {
    if (!window.ABCJS) throw new Error('乐谱渲染器尚未加载');
    await loadMelodySamples();
    var parsed = ABCJS.parseOnly(String(abc || ''));
    if (!parsed || !parsed.length) throw new Error('乐谱内容为空');
    var bytes = ABCJS.synth.getMidiFile(parsed[0], { midiOutputType: 'binary' });
    var notes = midiNotes(bytes);
    if (!notes.length) throw new Error('乐谱中没有可播放的音符');
    var rate = 22050, end = 0;
    notes.forEach(function (n) { end = Math.max(end, n.time + n.duration); });
    var samples = new Float32Array(Math.min(Math.ceil((end + 2) * rate), rate * 180));
    var harmonics = instrument === 'bianzhong' ? [1, .42, .24, .12] :
      instrument === 'dizi' || instrument === 'dongxiao' ? [1, .20, .08] :
      instrument === 'music_box' ? [1, .22, .10] : [1, .30, .08];
    notes.forEach(function (note) {
      var start = Math.floor(note.time * rate), count = Math.min(samples.length - start, Math.floor((note.duration + 0.22) * rate));
      if ((instrument === 'piano' || instrument === 'pipa' || instrument === 'guzheng') && sampleNote(samples, note, note.time, note.duration, rate, instrument)) return;
      var frequency = 440 * Math.pow(2, (note.note - 69) / 12), gain = Math.min(.22, .12 * Math.sqrt(note.velocity / 100));
      for (var i = 0; i < count; i++) {
        var t = i / rate, env = Math.min(1, t * 90) * (t > note.duration ? Math.max(0, 1 - (t - note.duration) / .22) : 1), wave = 0;
        for (var h = 0; h < harmonics.length; h++) wave += Math.sin(2 * Math.PI * frequency * (h + 1) * t) * harmonics[h];
        samples[start + i] += wave * env * gain;
      }
    });
    var peak = 0;
    for (var j = 0; j < samples.length; j++) peak = Math.max(peak, Math.abs(samples[j]));
    if (peak > .88) { var scale = .88 / peak; for (var k = 0; k < samples.length; k++) samples[k] *= scale; }
    return encodeWav(samples, rate);
  };
})();
