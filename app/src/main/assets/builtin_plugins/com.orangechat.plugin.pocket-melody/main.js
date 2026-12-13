// ═══════════════════════════════════════════════════════════════
// 灵动乐坊 (Pocket Melody) - main.js
// 运行在 OrangeChat QuickJS 沙箱环境
// ═══════════════════════════════════════════════════════════════

function normalizeInstrument(inst) {
  if (!inst) return 'guzheng';
  var s = String(inst).trim().toLowerCase();
  if (s.indexOf('琵琶') !== -1 || s.indexOf('pipa') !== -1) {
    return 'pipa';
  }
  if (s.indexOf('古筝') !== -1 || s.indexOf('guzheng') !== -1 || s.indexOf('zither') !== -1) {
    return 'guzheng';
  }
  if (s.indexOf('电子琴') !== -1 || s.indexOf('电钢琴') !== -1 || s.indexOf('electric') !== -1) {
    return 'piano';
  }
  if (s.indexOf('箫') !== -1 || s.indexOf('xiao') !== -1 || s.indexOf('长笛') !== -1 || s.indexOf('竖笛') !== -1 || s.indexOf('flute') !== -1 || s.indexOf('recorder') !== -1) {
    return 'dongxiao';
  }
  if (s.indexOf('竹笛') !== -1 || s.indexOf('笛') !== -1 || s.indexOf('dizi') !== -1) {
    return 'dizi';
  }
  if (s.indexOf('琴') !== -1 || s.indexOf('piano') !== -1 || s.indexOf('key') !== -1) {
    return 'piano';
  }
  if (s.indexOf('钟') !== -1 || s.indexOf('磬') !== -1 || s.indexOf('bianzhong') !== -1 || s.indexOf('chime') !== -1 || s.indexOf('bell') !== -1) {
    return 'bianzhong';
  }
  if (s.indexOf('八音') !== -1 || s.indexOf('box') !== -1 || s.indexOf('celesta') !== -1) {
    return 'music_box';
  }
  return 'guzheng';
}

function extractBpmFromAbc(abcCode) {
  if (!abcCode) return 88;
  var match = abcCode.match(/Q:\s*(?:1\/[248]\s*=\s*)?(\d+)/i);
  if (match && match[1]) {
    var val = parseInt(match[1], 10);
    if (!isNaN(val) && val >= 30 && val <= 300) return val;
  }
  return 88;
}

// ═══════════════════════════════════════════════════════════════
// AI 工具：生成 ABC 记谱法乐曲
// ═══════════════════════════════════════════════════════════════
function generate_melody(params) {
  try {
    if (!params) return { success: false, error: '参数不能为空' };
    if (typeof params === 'string') {
      try { params = JSON.parse(params); } catch (e) {}
    }
    var title = (params.title || '').trim();
    var abcCode = (params.abc_code || '').trim();
    if (!title) return { success: false, error: '曲名不能为空' };
    if (!abcCode) return { success: false, error: 'ABC 乐谱代码不能为空' };

    // 清理可能包含的 markdown 代码块包裹标记
    abcCode = abcCode.replace(/^```(?:abc)?\s*/i, '').replace(/\s*```$/, '').trim();

    var instrument = normalizeInstrument(params.instrument);
    var description = (params.description || '').trim();
    var bpm = parseInt(params.bpm, 10);
    if (isNaN(bpm) || bpm <= 0) {
      bpm = extractBpmFromAbc(abcCode);
    }

    var id = Date.now().toString() + '_' + Math.random().toString(36).substring(2, 8);
    var metadata = {
      id: id,
      title: title,
      abc_code: abcCode,
      instrument: instrument,
      description: description,
      bpm: bpm,
      created_at: new Date().toISOString()
    };

    // 核心修复：直接将曲目持久化存入主曲库 pocket_melody_library_v2，确保 WebView 打开即见
    var LIBRARY_KEY = 'pocket_melody_library_v2';
    if (typeof dataStore !== 'undefined' && dataStore.set) {
      var currentLibrary = [];
      try {
        var rawLib = dataStore.get(LIBRARY_KEY);
        if (rawLib) currentLibrary = JSON.parse(rawLib);
      } catch (e) {}
      if (!Array.isArray(currentLibrary)) currentLibrary = [];

      currentLibrary = currentLibrary.filter(function(item) { return item && item.id !== id; });
      currentLibrary.unshift(metadata);
      dataStore.set(LIBRARY_KEY, JSON.stringify(currentLibrary));

      // 同时写入 pending 键双保险
      dataStore.set('melody_pending_meta_' + id, JSON.stringify(metadata));
    }

    var instNames = {
      guzheng: '古筝',
      pipa: '琵琶',
      dizi: '竹笛',
      dongxiao: '箫笛',
      flute: '箫笛',
      piano: '古典钢琴',
      bianzhong: '编钟/云磬',
      music_box: '八音盒'
    };

    return {
      success: true,
      data: {
        id: id,
        title: title,
        instrument: instrument,
        instrument_name: instNames[instrument] || instrument,
        bpm: bpm,
        description: description,
        message: '乐曲《' + title + '》（' + (instNames[instrument] || instrument) + '）乐谱已生成并存入乐坊，打开插件页面即可试听、调速并移至系统后台常驻演奏。'
      }
    };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

// ═══════════════════════════════════════════════════════════════
// 后台音乐播放控制（Bridge.callFunction 映射）
// ═══════════════════════════════════════════════════════════════
function play_music(params) {
  try {
    if (typeof musicPlayer !== 'undefined' && musicPlayer && musicPlayer.play) {
      var path = (params && params.path) || '';
      var title = (params && params.title) || '灵动旋律';
      var artist = (params && (params.artist || params.instrument)) || '灵动乐坊';
      if (!path) return { success: false, error: '音频文件路径不能为空' };
      musicPlayer.play(path, title, artist);
      return { success: true };
    }
    return { success: false, error: '当前环境未提供 musicPlayer 宿主能力' };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

function pause_music() {
  try {
    if (typeof musicPlayer !== 'undefined' && musicPlayer && musicPlayer.pause) {
      musicPlayer.pause();
      return { success: true };
    }
    return { success: false };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

function resume_music() {
  try {
    if (typeof musicPlayer !== 'undefined' && musicPlayer && musicPlayer.resume) {
      musicPlayer.resume();
      return { success: true };
    }
    return { success: false };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

function stop_music() {
  try {
    if (typeof musicPlayer !== 'undefined' && musicPlayer && musicPlayer.stop) {
      musicPlayer.stop();
      return { success: true };
    }
    return { success: false };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

function get_music_status() {
  try {
    if (typeof musicPlayer !== 'undefined' && musicPlayer && musicPlayer.getStatus) {
      var status = musicPlayer.getStatus();
      return { success: true, data: status };
    }
    return { success: false, data: null };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

// 导出函数
exports.generate_melody = generate_melody;
exports.play_music = play_music;
exports.pause_music = pause_music;
exports.resume_music = resume_music;
exports.stop_music = stop_music;
exports.get_music_status = get_music_status;
