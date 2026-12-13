function getConfig() {
  var c = (typeof config !== 'undefined' && config) ? config : {};
  var key = (c.mimo_api_key || '').trim();
  if (key.indexOf('Bearer ') === 0) key = key.substring(7).trim();
  return {
    apiKey: key,
    sleepPrompt: (c.sleep_prompt || c.sleep_voice_prompt || '').trim(),
    truthPrompt: (c.truth_prompt || c.truth_voice_prompt || '').trim(),
    checkPrompt: (c.check_prompt || c.check_voice_prompt || '').trim()
  };
}

var MIMO_TTS_URL = 'https://api.xiaomimimo.com/v1/chat/completions';

// ═══════════════════════════════════════════════════════════════
// 栏目默认音色设计描述（Voice Design Prompt）
// ═══════════════════════════════════════════════════════════════
var DEFAULT_VOICE_DESIGN_PROMPTS = {
  sleep: '23-26岁年轻男生，音色干净清爽，略带低沉的颗粒感，清亮扎实，不单薄。哄睡时语气更温柔，语速稍慢，多一点轻柔气音与舒展停顿，像在夜里安静陪伴，让人慢慢放松下来。',
  truth: '23-26岁年轻男生，音色干净清爽，略带低沉的颗粒感，清亮扎实，不单薄。说话像跟熟人面对面闲聊，放松随性，边想边说，有即兴交谈的跳跃感。语速自然偏快，吐字干脆利落，气息连贯地往前走，快而不赶。整体语调平缓，起伏很小，接近平铺直叙，说到有意思的地方自然轻快一下，尾音干脆收住，带着让人舒服踏实的日常陪伴感，和一点若有若无的笑意。',
  check: '23-26岁年轻男生，音色干净清爽，略带低沉的颗粒感，清亮扎实，不单薄。说话像跟熟人面对面闲聊，放松随性，边想边说，有即兴交谈的跳跃感。语速自然偏快，吐字干脆利落，气息连贯地往前走，快而不赶。整体语调平缓，起伏很小，接近平铺直叙，说到有意思的地方自然轻快一下，尾音干脆收住，带着让人舒服踏实的日常陪伴感，和一点若有若无的笑意。'
};

function getVoicePrompt(program) {
  var cfg = getConfig();
  if (program === 'sleep') {
    return cfg.sleepPrompt || DEFAULT_VOICE_DESIGN_PROMPTS.sleep;
  }
  if (program === 'check') {
    return cfg.checkPrompt || DEFAULT_VOICE_DESIGN_PROMPTS.check;
  }
  return cfg.truthPrompt || DEFAULT_VOICE_DESIGN_PROMPTS.truth;
}

// ═══════════════════════════════════════════════════════════════
// 分段策略：500字以上 TTS 模型开始出 bug，取安全值350
// ═══════════════════════════════════════════════════════════════
var MAX_CHARS_PER_CALL = 350;
var TTS_MAX_RETRIES = 2;

// ═══════════════════════════════════════════════════════════════
// 智能分段：按段落 → 句子 → 子句 → 强制切分 逐级细化
// ═══════════════════════════════════════════════════════════════
function splitScript(script) {
  if (!script) return [];
  script = script.trim();
  if (script.length <= MAX_CHARS_PER_CALL) return [script];

  var units = [];
  var paragraphs = script.split(/\n+/);

  for (var p = 0; p < paragraphs.length; p++) {
    var para = paragraphs[p].trim();
    if (!para) continue;

    if (para.length <= MAX_CHARS_PER_CALL) {
      units.push(para);
    } else {
      var sentences = para.split(/(?<=[。！？；!?;\n])/);
      for (var s = 0; s < sentences.length; s++) {
        var sent = sentences[s].trim();
        if (!sent) continue;
        if (sent.length <= MAX_CHARS_PER_CALL) {
          units.push(sent);
        } else {
          var clauses = sent.split(/(?<=[，、,])/);
          for (var c = 0; c < clauses.length; c++) {
            var clause = clauses[c].trim();
            if (!clause) continue;
            if (clause.length <= MAX_CHARS_PER_CALL) {
              units.push(clause);
            } else {
              while (clause.length > 0) {
                units.push(clause.substring(0, MAX_CHARS_PER_CALL));
                clause = clause.substring(MAX_CHARS_PER_CALL);
              }
            }
          }
        }
      }
    }
  }

  var segments = [];
  var current = '';
  for (var i = 0; i < units.length; i++) {
    var unit = units[i];
    if (!unit) continue;
    if (current.length === 0) {
      current = unit;
    } else if ((current.length + 1 + unit.length) <= MAX_CHARS_PER_CALL) {
      current = current + '\n' + unit;
    } else {
      segments.push(current);
      current = unit;
    }
  }
  if (current) segments.push(current);
  return segments;
}

// ═══════════════════════════════════════════════════════════════
// 调用 MiMo voicedesign TTS
// ═══════════════════════════════════════════════════════════════
function callTTS(text, program) {
  var body = {
    model: 'mimo-v2.5-tts-voicedesign',
    messages: [
      { role: 'user', content: getVoicePrompt(program) },
      { role: 'assistant', content: text }
    ],
    audio: {
      format: 'mp3',
      optimize_text_preview: false
    }
  };

  var res = fetch(MIMO_TTS_URL, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Authorization': 'Bearer ' + getConfig().apiKey
    },
    body: JSON.stringify(body)
  });

  if (!res.ok) {
    var errText = res.text();
    throw new Error('MiMo TTS HTTP ' + res.status + ': ' + errText);
  }

  var data = res.json();
  var message = data.choices && data.choices[0] && data.choices[0].message;
  if (!message || !message.audio || !message.audio.data) {
    throw new Error('TTS返回数据格式异常: ' + JSON.stringify(data).substring(0, 500));
  }

  return message.audio.data;
}

// ═══════════════════════════════════════════════════════════════
// 带重试的 TTS 调用
// ═══════════════════════════════════════════════════════════════
function callTTSWithRetry(text, program) {
  var lastError;
  for (var attempt = 0; attempt <= TTS_MAX_RETRIES; attempt++) {
    try {
      return callTTS(text, program);
    } catch (e) {
      lastError = e;
    }
  }
  throw lastError;
}

// ═══════════════════════════════════════════════════════════════
// 音频暂存于宿主 dataStore，页面随后搬入插件私有文件目录
// ═══════════════════════════════════════════════════════════════
function savePendingSegment(audioB64, segmentIndex, groupId) {
  var chunkSize = 240000;
  var chunkCount = Math.ceil(audioB64.length / chunkSize);
  var keys = [];
  for (var i = 0; i < chunkCount; i++) {
    var key = 'radio_pending_audio_' + groupId + '_seg' + segmentIndex + '_part' + i;
    dataStore.set(key, audioB64.substring(i * chunkSize, (i + 1) * chunkSize));
    keys.push(key);
  }
  return { index: segmentIndex, keys: keys };
}

// ═══════════════════════════════════════════════════════════════
// 顺序生成所有分段（QuickJS 兼容：同步 fetch，无 Promise）
// ═══════════════════════════════════════════════════════════════
function generateAllSegments(segments, groupId, program) {
  var saved = [];
  var failures = 0;
  for (var i = 0; i < segments.length; i++) {
    try {
      var b64Audio = callTTSWithRetry(segments[i], program);
      saved.push(savePendingSegment(b64Audio, i, groupId));
    } catch (e) {
      failures++;
    }
  }
  return { segments: saved, failures: failures };
}

// ═══════════════════════════════════════════════════════════════
// 主函数：生成电台节目音频
// ═══════════════════════════════════════════════════════════════
function generate_radio_audio(params) {
  try {
    var script = (params.script || '').trim();
    if (!script) return { success: false, error: '节目稿不能为空' };

    var cfg = getConfig();
    if (!cfg.apiKey) return { success: false, error: 'MiMo API Key 未配置' };
    var rawProg = String(params.program || '').trim().toLowerCase();
    var program = 'truth';
    if (rawProg === 'sleep' || rawProg === '晚安' || rawProg === '哄睡') {
      program = 'sleep';
    } else if (rawProg === 'check' || rawProg === 'self_check' || rawProg === 'power_check' || rawProg === 'power_on_check' || rawProg.indexOf('自检') !== -1 || rawProg.indexOf('上电') !== -1) {
      program = 'check';
    } else {
      program = 'truth';
    }
    var defaultTitles = { sleep: '晚安节目', truth: '较真漫谈', check: '上电自检' };
    var title = (params.title || '').trim() || defaultTitles[program] || '电台节目';
    var segments = splitScript(script);
    var groupId = Date.now().toString() + '-' + Math.random().toString(36).slice(2, 8);

    // 同步生成所有分段（fetch 在 QuickJS 中是同步的），不再自动清理旧节目
    var result = generateAllSegments(segments, groupId, program);
    if (result.segments.length === 0) return { success: false, error: '音频生成失败，请稍后重试' };
    var metadata = {
      group_id: groupId,
      title: title,
      program: program,
      script: script,
      created_at: new Date().toISOString(),
      segments: result.segments,
      failed_segments: result.failures
    };
    dataStore.set('radio_pending_meta_' + groupId, JSON.stringify(metadata));

    return {
      success: true,
      data: {
        group_id: groupId,
        title: title,
        program: program,
        total_segments: result.segments.length,
        failed_segments: result.failures,
        voice_model: 'mimo-v2.5-tts-voicedesign',
        script_length: script.length,
        message: '电台节目已生成：' + title + '（' + result.segments.length + ' 段音频）'
      }
    };
  } catch (e) {
    return { success: false, error: e.message || String(e) };
  }
}

// ═══════════════════════════════════════════════════════════════
exports.generate_radio_audio = generate_radio_audio;
