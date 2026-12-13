(function() {
    function parseMidiEvents(bytes) {
      var p = 0;
      function readStr(len) {
        var s = '';
        for (var i = 0; i < len; i++) s += String.fromCharCode(bytes[p++]);
        return s;
      }
      function readUint16() {
        var v = (bytes[p] << 8) | bytes[p+1];
        p += 2;
        return v;
      }
      function readUint32() {
        var v = ((bytes[p] << 24) | (bytes[p+1] << 16) | (bytes[p+2] << 8) | bytes[p+3]) >>> 0;
        p += 4;
        return v;
      }
      function readVarLen() {
        var v = 0;
        while (true) {
          var b = bytes[p++];
          v = (v << 7) | (b & 0x7f);
          if (!(b & 0x80)) break;
        }
        return v;
      }

      var header = readStr(4);
      if (header !== 'MThd') return { bpm: 80, notes: [] };
      readUint32(); // headerLen
      var format = readUint16();
      var numTracks = readUint16();
      var division = readUint16(); // ticks per quarter note
      if (!division) division = 480;

      var notes = [];
      var tempo = 500000; // default 120 bpm

      for (var t = 0; t < numTracks; t++) {
        var trkHeader = readStr(4);
        var trkLen = readUint32();
        var trkEnd = p + trkLen;
        var tick = 0;
        var runningStatus = 0;
        var activeNotes = {};

        while (p < trkEnd) {
          var delta = readVarLen();
          tick += delta;
          var status = bytes[p];
          if (status & 0x80) {
            runningStatus = status;
            p++;
          } else {
            status = runningStatus;
          }

          var msgType = status & 0xf0;
          if (status === 0xff) {
            var metaType = bytes[p++];
            var metaLen = readVarLen();
            if (metaType === 0x51 && metaLen === 3) {
              tempo = (bytes[p] << 16) | (bytes[p+1] << 8) | bytes[p+2];
            }
            p += metaLen;
          } else if (msgType === 0x90) {
            var note = bytes[p++];
            var vel = bytes[p++];
            if (vel > 0) {
              activeNotes[note] = { tick: tick, vel: vel };
            } else if (activeNotes[note]) {
              notes.push({ note: note, startTick: activeNotes[note].tick, durationTicks: tick - activeNotes[note].tick, velocity: activeNotes[note].vel });
              delete activeNotes[note];
            }
          } else if (msgType === 0x80) {
            var noteOff = bytes[p++];
            var velOff = bytes[p++];
            if (activeNotes[noteOff]) {
              notes.push({ note: noteOff, startTick: activeNotes[noteOff].tick, durationTicks: tick - activeNotes[noteOff].tick, velocity: activeNotes[noteOff].vel });
              delete activeNotes[noteOff];
            }
          } else if (msgType === 0xc0 || msgType === 0xd0) {
            p += 1;
          } else {
            p += 2;
          }
        }
      }

      var secPerTick = (tempo / 1000000) / division;
      var result = notes.map(function(n) {
        return {
          note: n.note,
          velocity: n.velocity,
          time: n.startTick * secPerTick,
          duration: Math.max(0.08, n.durationTicks * secPerTick)
        };
      }).sort(function(a, b) { return a.time - b.time; });

      return { bpm: Math.round(60000000 / tempo), notes: result };
    }

    // ═══════════════════════════════════════════════════════════════
    // ═══════════════════════════════════════════════════════════════
    // 纯本地 Web Audio 算法声音合成器（深度物理建模与谐波衰减）
    // ═══════════════════════════════════════════════════════════════
    function midiToFreq(m) {
      return 440 * Math.pow(2, (m - 69) / 12);
    }

    // ═══════════════════════════════════════════════════════════════
    // 乐器物理声学建模合成器（数字波导与共鸣箱卷积建模）
    // ═══════════════════════════════════════════════════════════════
    function createBiquad(type, freq, Q, gainDb, fs) {
      var w0 = 2 * Math.PI * freq / fs;
      var alpha = Math.sin(w0) / (2 * Q);
      var A = Math.pow(10, gainDb / 40);
      var b0 = 0, b1 = 0, b2 = 0, a0 = 1, a1 = 0, a2 = 0;

      if (type === 'peaking') {
        b0 = 1 + alpha * A;
        b1 = -2 * Math.cos(w0);
        b2 = 1 - alpha * A;
        a0 = 1 + alpha / A;
        a1 = -2 * Math.cos(w0);
        a2 = 1 - alpha / A;
      }
      return {
        b0: b0 / a0, b1: b1 / a0, b2: b2 / a0, a1: a1 / a0, a2: a2 / a0,
        x1: 0, x2: 0, y1: 0, y2: 0,
        process: function(x) {
          var y = this.b0 * x + this.b1 * this.x1 + this.b2 * this.x2 - this.a1 * this.y1 - this.a2 * this.y2;
          this.x2 = this.x1; this.x1 = x;
          this.y2 = this.y1; this.y1 = y;
          return y;
        }
      };
    }

    // 1. 古筝：数字波导物理琴弦模型（Digital Waveguide）+ 泡桐音箱腔体双共鸣 + 触弦微降调与长音吟揉
    function renderGuzhengNote(track, midiNote, startTime, duration, sampleRate) {
      var f0 = midiToFreq(midiNote);
      var period = sampleRate / f0;
      var L = Math.floor(period);
      var startIdx = Math.floor(startTime * sampleRate);
      var totalSamples = Math.floor(sampleRate * Math.min(3.8, duration + 1.8));
      var delayLength = Math.ceil(period / 0.997) + 2;
      var buf = new Float32Array(delayLength);

      // 假甲拨弦初始激振：低通塑形白噪脉冲（真实丝弦物理初位移）
      var lp = 0;
      for (var i = 0; i < delayLength; i++) {
        var noise = (Math.random() * 2 - 1);
        lp += 0.26 * (noise - lp);
        var shape = Math.sin(Math.PI * i / L);
        buf[i] = (lp * 0.65 + Math.sin(2 * Math.PI * i / L) * 0.35) * shape * 0.72;
      }

      // 泡桐木弧形音箱共鸣腔（270Hz 腔体深空灵 + 480Hz 木质板共鸣）
      var body1 = createBiquad('peaking', 270, 2.5, 4.0, sampleRate);
      var body2 = createBiquad('peaking', 480, 2.0, 3.0, sampleRate);

      var ptr = 0, prev = 0, vibPhase = 0;

      for (var n = 0; n < totalSamples; n++) {
        if (startIdx + n >= track.length) break;
        var t = n / sampleRate;

        // 触弦初速度张力跌落（35ms 内释放 +1.2% 音高跌落）
        var pitchBend = 1.0 + 0.012 * Math.exp(-t / 0.035);

        // 左手吟揉音（发音 250ms 后缓起 4.2Hz，微调波导等效长度）
        if (t > 0.25) {
          vibPhase += 2 * Math.PI * 4.2 / sampleRate;
          pitchBend += Math.sin(vibPhase) * 0.003 * Math.min(1.0, (t - 0.25) / 0.3);
        }

        var effPeriod = period / pitchBend;

        // 读取写指针之前的分数延迟；缓冲覆盖揉音时的最长周期。
        var readPos = (ptr - effPeriod + delayLength) % delayLength;
        var p0 = Math.floor(readPos);
        var p1 = (p0 + 1) % delayLength;
        var frac = readPos - p0;
        var current = (1 - frac) * buf[p0] + frac * buf[p1];

        var stringOut = current;
        var bodyOut = body2.process(body1.process(stringOut));
        track[startIdx + n] += (stringOut * 0.50 + bodyOut * 0.50) * 0.44;

        // 延音悠长沉稳（循环衰减因子 0.9958）
        var filtered = 0.5 * (current + prev) * 0.9958;
        prev = current;
        buf[ptr] = filtered;
        ptr = (ptr + 1) % delayLength;
      }
    }

    // 真实单音 PCM 采样随插件离线内置，首次使用时解码并缓存。
    var decodedInstrumentSamples = {};
    function getInstrumentSamples(instrument) {
      if (decodedInstrumentSamples[instrument]) return decodedInstrumentSamples[instrument];
      var bank = MELODY_SAMPLE_BANKS[instrument];
      if (!bank || !bank.samples.length) throw new Error('缺少乐器采样: ' + instrument);
      var samples = bank.samples.map(function(entry) {
        var binary = atob(entry.pcm);
        var data = new Float32Array(binary.length / 2);
        for (var i = 0; i < data.length; i++) {
          var value = binary.charCodeAt(i * 2) | (binary.charCodeAt(i * 2 + 1) << 8);
          data[i] = (value >= 32768 ? value - 65536 : value) / 32768;
        }
        return { note: entry.note, data: data };
      });
      return decodedInstrumentSamples[instrument] = { sampleRate: bank.sampleRate, samples: samples };
    }

    function renderSampledNote(track, midiNote, startTime, duration, sampleRate, instrument, velocity) {
      var bank = getInstrumentSamples(instrument);
      var nearest = bank.samples[0];
      for (var j = 1; j < bank.samples.length; j++) {
        if (Math.abs(bank.samples[j].note - midiNote) < Math.abs(nearest.note - midiNote)) nearest = bank.samples[j];
      }
      var step = bank.sampleRate / sampleRate * Math.pow(2, (midiNote - nearest.note) / 12);
      var start = Math.floor(startTime * sampleRate);
      var releaseTime = instrument === 'piano' ? 0.24 : 0.14;
      var count = Math.min(track.length - start, Math.floor((duration + releaseTime) * sampleRate),
                           Math.floor((nearest.data.length - 1) / step));
      var gain = (instrument === 'piano' ? 0.85 : 0.65) * Math.sqrt((velocity || 85) / 100);
      for (var n = 0; n < count; n++) {
        var pos = n * step;
        var index = Math.floor(pos);
        var frac = pos - index;
        var value = nearest.data[index] * (1 - frac) + nearest.data[index + 1] * frac;
        var t = n / sampleRate;
        var envelope = Math.min(1, n / (sampleRate * 0.001));
        if (t > duration) envelope *= Math.exp(-(t - duration) / (releaseTime / 5));
        envelope *= Math.min(1, (count - n - 1) / (sampleRate * 0.015));
        track[start + n] += value * gain * envelope;
      }
    }

    // 2. 琵琶：PipaSet 实录弹挑单音。
    function renderPipaNote(track, midiNote, startTime, duration, sampleRate, velocity) {
      renderSampledNote(track, midiNote, startTime, duration, sampleRate, 'pipa', velocity);
    }

    // 3. 竹笛：恢复原合成器音色。
    function renderDiziNote(track, midiNote, startTime, duration, sampleRate) {
      var freq = midiToFreq(midiNote);
      var startIdx = Math.floor(startTime * sampleRate);
      var noteDuration = duration + 0.10;
      var numSamples = Math.floor(sampleRate * noteDuration);

      var attack = Math.floor(sampleRate * 0.038);
      var release = Math.floor(sampleRate * 0.075);

      var p1 = 0, p2 = 0, p3 = 0, vibPhase = 0;
      var lp = 0;

      for (var i = 0; i < numSamples; i++) {
        if (startIdx + i >= track.length) break;
        var t = i / sampleRate;

        // 笛韵延迟揉音（发音 120ms 后起颤，4.8Hz，轻巧灵动）
        var vibDelay = Math.min(1.0, Math.max(0, (t - 0.12) / 0.18));
        vibPhase += 2 * Math.PI * 4.8 / sampleRate;
        var vib = Math.sin(vibPhase) * 2.2 * vibDelay;

        var f = freq + vib;
        p1 += 2 * Math.PI * f / sampleRate;
        p2 += 2 * Math.PI * (f * 2) / sampleRate;
        p3 += 2 * Math.PI * (f * 3) / sampleRate;

        // 笛膜非线性振动：通过软饱和生成特征奇次谐波（清脆而不吵）
        var rawCore = Math.sin(p1) + Math.sin(p2) * 0.20 + Math.sin(p3) * 0.12;
        var membrane = Math.tanh(1.22 * rawCore);

        // 平滑单极低通滤波（截止频率约 3.3kHz，消除耳刺的高频噪响）
        lp += 0.34 * (membrane - lp);

        // 柔和气音
        var breath = (Math.random() * 2 - 1) * 0.014;

        // 余弦呼吸包络
        var env = 1.0;
        if (i < attack) {
          env = 0.5 * (1 - Math.cos(Math.PI * i / attack));
        } else if (i > numSamples - release) {
          env = 0.5 * (1 + Math.cos(Math.PI * (i - (numSamples - release)) / release));
        }

        track[startIdx + i] += (lp + breath) * env * 0.38;
      }
    }

    // 4. 洞箫：竖吹U型吹口、无膜管鸣，纯真基频占绝大多数、深沉幽咽、天鹅绒般温润纯净
    function renderDongxiaoNote(track, midiNote, startTime, duration, sampleRate) {
      var freq = midiToFreq(midiNote);
      var startIdx = Math.floor(startTime * sampleRate);
      var noteDuration = duration + 0.16;
      var numSamples = Math.floor(sampleRate * noteDuration);

      var attack = Math.floor(sampleRate * 0.065);
      var release = Math.floor(sampleRate * 0.110);

      var p1 = 0, p2 = 0, p3 = 0, vibPhase = 0;
      var lp = 0;

      for (var i = 0; i < numSamples; i++) {
        if (startIdx + i >= track.length) break;
        var t = i / sampleRate;

        // 洞箫深沉慢揉音（发音 180ms 后起颤，4.0Hz 深沉气韵）
        var vibDelay = Math.min(1.0, Math.max(0, (t - 0.18) / 0.25));
        vibPhase += 2 * Math.PI * 4.0 / sampleRate;
        var vib = Math.sin(vibPhase) * 1.6 * vibDelay;

        var f = freq + vib;
        p1 += 2 * Math.PI * f / sampleRate;
        p2 += 2 * Math.PI * (f * 2) / sampleRate;
        p3 += 2 * Math.PI * (f * 3) / sampleRate;

        // 洞箫声学特征：基频能量极高（78%），二泛音温厚（18%），三泛音微弱（4%），无高阶泛音
        var s1 = Math.sin(p1) * 0.78;
        var s2 = Math.sin(p2) * 0.18;
        var s3 = Math.sin(p3) * 0.04;

        // 极轻微的深沉粉红管腔气流
        var breath = (Math.random() * 2 - 1) * 0.010;

        // 低通平滑滤波（截止约 1.8kHz，完全滤去尖利感，呈现纯木管幽咽质感）
        var tone = s1 + s2 + s3;
        lp += 0.22 * (tone - lp);

        var env = 1.0;
        if (i < attack) {
          env = 0.5 * (1 - Math.cos(Math.PI * i / attack));
        } else if (i > numSamples - release) {
          env = 0.5 * (1 + Math.cos(Math.PI * (i - (numSamples - release)) / release));
        }

        track[startIdx + i] += (lp + breath) * env * 0.40;
      }
    }

    // 6. 古典钢琴：Salamander Grand Piano 实录三角钢琴采样。
    function renderPianoNote(track, midiNote, startTime, duration, sampleRate, velocity) {
      renderSampledNote(track, midiNote, startTime, duration, sampleRate, 'piano', velocity);
    }

    // 7. 编钟/云磬：宏远青铜撞击与非谐波泛音
    function renderBianzhongNote(track, midiNote, startTime, duration, sampleRate) {
      var freq = midiToFreq(midiNote);
      var startIdx = Math.floor(startTime * sampleRate);
      var noteDuration = Math.min(4.8, duration + 2.5);
      var numSamples = Math.floor(sampleRate * noteDuration);

      var partials = [
        { mult: 1.0, gain: 0.55, decay: 2.6 },
        { mult: 1.414, gain: 0.30, decay: 1.7 },
        { mult: 2.76, gain: 0.18, decay: 0.95 },
        { mult: 5.4, gain: 0.10, decay: 0.45 }
      ];

      for (var i = 0; i < numSamples; i++) {
        if (startIdx + i >= track.length) break;
        var t = i / sampleRate;
        var sample = 0;
        for (var p = 0; p < partials.length; p++) {
          var part = partials[p];
          sample += Math.sin(2 * Math.PI * (freq * part.mult) * t) * part.gain * Math.exp(-t / (part.decay * 0.45));
        }
        track[startIdx + i] += sample * 0.38;
      }
    }

    // 8. 八音盒：清澈纯纯单钢齿拨音与微铃泛音
    function renderMusicBoxNote(track, midiNote, startTime, duration, sampleRate) {
      var freq = midiToFreq(midiNote);
      var startIdx = Math.floor(startTime * sampleRate);
      var noteDuration = Math.min(2.8, duration + 1.2);
      var numSamples = Math.floor(sampleRate * noteDuration);

      for (var i = 0; i < numSamples; i++) {
        if (startIdx + i >= track.length) break;
        var t = i / sampleRate;
        var s1 = Math.sin(2 * Math.PI * freq * t);
        var s2 = Math.sin(2 * Math.PI * (freq * 2) * t) * 0.18;
        var env = Math.exp(-t / 0.58);
        track[startIdx + i] += (s1 + s2) * env * 0.36;
      }
    }

    // 渲染全曲为 Float32Array 连续波形（附带水榭空间微共鸣）
    function synthesizeScoreToBuffer(parsedMidi, instrument, targetBpm, sampleRate) {
      var bpmRatio = (parsedMidi.bpm || 80) / (targetBpm || 80);
      var notes = parsedMidi.notes;
      if (!notes || !notes.length) return new Float32Array(sampleRate);

      var maxEndTime = 0;
      for (var n = 0; n < notes.length; n++) {
        var scaledTime = notes[n].time * bpmRatio;
        var scaledDur = notes[n].duration * bpmRatio;
        if (scaledTime + scaledDur > maxEndTime) maxEndTime = scaledTime + scaledDur;
      }

      var totalDuration = maxEndTime + 1.8;
      if (!Number.isFinite(totalDuration) || totalDuration > 480) throw new Error("乐谱时长超过 8 分钟"); // 余韵留白
      var track = new Float32Array(Math.floor(sampleRate * totalDuration));

      for (var i = 0; i < notes.length; i++) {
        var note = notes[i];
        var sTime = note.time * bpmRatio;
        var sDur = note.duration * bpmRatio;

        switch(instrument) {
          case 'pipa':
            renderPipaNote(track, note.note, sTime, sDur, sampleRate, note.velocity);
            break;
          case 'dizi':
            renderDiziNote(track, note.note, sTime, sDur, sampleRate);
            break;
          case 'dongxiao':
          case 'flute': // 旧版暖调长笛兼容到合并音色
            renderDongxiaoNote(track, note.note, sTime, sDur, sampleRate);
            break;
          case 'piano':
            renderPianoNote(track, note.note, sTime, sDur, sampleRate, note.velocity);
            break;
          case 'guzheng':
            renderSampledNote(track, note.note, sTime, sDur, sampleRate, 'guzheng', note.velocity);
            break;
          case 'bianzhong':
            renderBianzhongNote(track, note.note, sTime, sDur, sampleRate);
            break;
          case 'music_box':
            renderMusicBoxNote(track, note.note, sTime, sDur, sampleRate);
            break;
          case 'guzheng':
          default:
            renderGuzhengNote(track, note.note, sTime, sDur, sampleRate);
            break;
        }
      }

      // 水榭空间微混响（消除干涩数字生硬感，赋予民乐空灵通透的空间感）
      var d1 = Math.floor(sampleRate * 0.034); // 34ms
      var d2 = Math.floor(sampleRate * 0.058); // 58ms
      // 实录音色保留原录音空间，避免额外短延迟染色。
      var roomGain = (instrument === 'piano' || instrument === 'pipa' || instrument === 'guzheng') ? 0 : 1;
      for (var r = 0; r < track.length; r++) {
        var echo = 0;
        if (r >= d1) echo += track[r - d1] * 0.13;
        if (r >= d2) echo += track[r - d2] * 0.07;
        track[r] += echo * roomGain;
      }

      // 归一化防爆音
      var peak = 0;
      for (var k = 0; k < track.length; k++) {
        var a = Math.abs(track[k]);
        if (a > peak) peak = a;
      }
      if (peak > 0.88) {
        var scale = 0.88 / peak;
        for (var m = 0; m < track.length; m++) track[m] *= scale;
      }

      return track;
    }

    // ═══════════════════════════════════════════════════════════════
    // WAV 格式 Blob 生成器（用于原生 HTML5 连续循环播放）
    // ═══════════════════════════════════════════════════════════════
    function encodeWAV(samples, sampleRate) {
      var buffer = new ArrayBuffer(44 + samples.length * 2);
      var view = new DataView(buffer);
      function writeString(offset, string) {
        for (var i = 0; i < string.length; i++) view.setUint8(offset + i, string.charCodeAt(i));
      }
      writeString(0, 'RIFF');
      view.setUint32(4, 36 + samples.length * 2, true);
      writeString(8, 'WAVE');
      writeString(12, 'fmt ');
      view.setUint32(16, 16, true);
      view.setUint16(20, 1, true); // PCM
      view.setUint16(22, 1, true); // mono
      view.setUint32(24, sampleRate, true);
      view.setUint32(28, sampleRate * 2, true);
      view.setUint16(32, 2, true);
      view.setUint16(34, 16, true);
      writeString(36, 'data');
      view.setUint32(40, samples.length * 2, true);

      var offset = 44;
      for (var i = 0; i < samples.length; i++) {
        var s = Math.max(-1, Math.min(1, samples[i]));
        view.setInt16(offset, s < 0 ? s * 0x8000 : s * 0x7FFF, true);
        offset += 2;
      }

      // 转为 base64
      var bytes = new Uint8Array(buffer);
      var binary = '';
      var len = bytes.byteLength;
      var chunkSize = 8192;
      for (var c = 0; c < len; c += chunkSize) {
        var slice = bytes.subarray(c, Math.min(c + chunkSize, len));
        binary += String.fromCharCode.apply(null, slice);
      }
      return btoa(binary);
    }


    window.renderStudioScore = function(abc, instrument, bpm) {
      var parsed = ABCJS.parseOnly(abc);
      if (!parsed.length) throw new Error('无法读取 ABC 乐谱');
      var midi = parseMidiEvents(ABCJS.synth.getMidiFile(parsed[0], { midiOutputType: 'binary' }));
      if (!midi.notes.length) throw new Error('乐谱没有可播放的音符');
      var rate = 24000;
      var samples = synthesizeScoreToBuffer(midi, instrument, bpm || midi.bpm, rate);
      return { base64: encodeWAV(samples, rate), duration: samples.length / rate };
    };
})();
