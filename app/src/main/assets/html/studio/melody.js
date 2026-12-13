  (function(){
    'use strict';

    // ═══════════════════════════════════════════════════════════════
    // 初始典藏乐谱预设（八大独立乐器物理声学演示曲目）
    // ═══════════════════════════════════════════════════════════════
    var PRESET_TUNES = [
      {
        id: 'preset_jasmine',
        title: '茉莉花',
        instrument: 'guzheng',
        bpm: 76,
        description: '江南民歌经典，五声音阶宛转悠扬，古筝泡桐共鸣清丽流转。',
        abc_code: 'X:1\nT:茉莉花\nM:2/4\nL:1/8\nQ:1/4=76\nK:G\nE E G A | B d B A | G G A B | A G E2 |\nE E G A | B d B A | G G A B | A G E2 |\nB B B A | G E D2 | E E G A | B d B A |\nG2 A2 | G4 |]'
      },
      {
        id: 'preset_white_snow',
        title: '阳春白雪',
        instrument: 'pipa',
        bpm: 104,
        description: '琵琶文武兼备经典名曲，旋律清脆明亮，颗粒弹挑跳跃生动。',
        abc_code: 'X:6\nT:阳春白雪\nM:2/4\nL:1/16\nQ:1/4=104\nK:D\na2fe d2B2 | A2BA F4 | d2ef a2fe | d2B2 A4 |\na2a2 f2a2 | e2e2 d4 | d2ef a2fe | d2d2 d4 |]'
      },
      {
        id: 'preset_spring_dawn',
        title: '姑苏春晓',
        instrument: 'dizi',
        bpm: 92,
        description: '竹笛膜鸣清朗灵动，晨晓微风吹拂太湖，啼鸟弄晴，水波微澜。',
        abc_code: 'X:2\nT:姑苏春晓\nM:2/4\nL:1/16\nQ:1/4=92\nK:D\nd2ef d2B2 | A2BA F4 | d2ef a2fe | d2ef e4 |\na2fe d2BA | B2dB A4 | F2ED E2FA | d2d2 d4 |]'
      },
      {
        id: 'preset_autumn_moon',
        title: '平沙落雁',
        instrument: 'dongxiao',
        bpm: 54,
        description: '柔和箫笛音色，幽咽低回，如泣如诉。',
        abc_code: 'X:7\nT:平沙落雁\nM:4/4\nL:1/4\nQ:1/4=54\nK:D\nD2 F A | B2 A2 | F2 E D | E4 |\nA2 B d | B2 A2 | F A B A | D4 |]'
      },
      {
        id: 'preset_green_sleeves',
        title: '绿袖子',
        instrument: 'flute',
        bpm: 72,
        description: '柔和箫笛音色，温润如歌，柔和舒展。',
        abc_code: 'X:5\nT:绿袖子\nM:3/4\nL:1/8\nQ:1/4=72\nK:Em\nE2 | G3 A B2 | c3 B A2 | F3 D E2 | F4 D2 |\nG3 A B2 | c3 B A2 | B3 ^c ^d2 | e4 e2 |\ng3 f e2 | d3 B G2 | F3 D E2 | F4 D2 |\nG3 A B2 | c3 B A2 | B3 ^c ^d2 | e4 |]'
      },
      {
        id: 'preset_elise',
        title: '致爱丽丝',
        instrument: 'piano',
        bpm: 78,
        description: '贝多芬浪漫钢琴小品，三角钢琴实录采样，保留击槌、琴弦与音板的自然共鸣。',
        abc_code: 'X:8\nT:致爱丽丝\nM:3/8\nL:1/16\nQ:1/8=126\nK:Am\ne ^d | e ^d e B =d c | A4 z c | E A B4 | z E ^G B | c4 z e |\ne ^d e B =d c | A4 z c | E A B4 | z E c B | A4 |]'
      },
      {
        id: 'preset_maple_bridge',
        title: '枫桥夜泊',
        instrument: 'bianzhong',
        bpm: 60,
        description: '月落乌啼霜满天，姑苏城外寒山寺，夜半钟声到客船。',
        abc_code: 'X:3\nT:枫桥夜泊\nM:3/4\nL:1/4\nQ:1/4=60\nK:C\nC2 E | G2 A | c2 d | c3 |\nA2 G | E2 D | C2 D | E3 |\nG2 A | c2 e | d2 c | A3 |\nG2 E | D2 C | D2 E | C3 |]'
      },
      {
        id: 'preset_little_star',
        title: '晚安星辰',
        instrument: 'music_box',
        bpm: 68,
        description: '纯净梦幻的八音盒旋律，伴你安稳入眠。',
        abc_code: 'X:4\nT:晚安星辰\nM:4/4\nL:1/4\nQ:1/4=68\nK:C\nC C G G | A A G2 | F F E E | D D C2 |\nG G F F | E E D2 | G G F F | E E D2 |\nC C G G | A A G2 | F F E E | D D C2 |]'
      }
    ];

    var INSTRUMENT_NAMES = {
      guzheng: '古筝',
      pipa: '琵琶',
      dizi: '竹笛',
      dongxiao: '箫笛',
      flute: '箫笛', // 兼容旧乐谱
      piano: '古典钢琴',
      bianzhong: '编钟/云磬',
      music_box: '八音盒'
    };

    var currentTune = null;
    var tunes = [];
    var currentInst = 'guzheng';
    var currentBpm = 76;
    var isLooping = true;
    var isExportingTune = false;
    var playback = {};
    var starting = false;
    var lastLibraryRaw = null;
    var renderCache = null;
    var suppressedPresets = JSON.parse(localStorage.getItem('studio_hidden_presets') || '[]');

    function showToast(msg) {
      var t = document.getElementById('toast');
      t.textContent = msg;
      t.classList.add('show');
      setTimeout(function() { t.classList.remove('show'); }, 2200);
    }

    function renderedTune() {
      if (!currentTune) throw new Error('请先选择乐谱');
      var key = JSON.stringify([currentTune.abc_code, currentInst, currentBpm]);
      if (!renderCache || renderCache.key !== key) {
        renderCache = { key: key, audio: renderStudioScore(currentTune.abc_code, currentInst, currentBpm) };
      }
      return renderCache.audio;
    }

    async function exportTuneForRadio(tune) {
      if (isExportingTune) return;
      isExportingTune = true;
      try {
        var name = String(tune.title).replace(/[^\p{L}\p{N}_ -]/gu, '_').slice(0, 60) || '乐坊曲目';
        var audio = renderStudioScore(tune.abc_code, tune.instrument, tune.bpm);
        var result = await studio('exportAudio', { name: name + '.wav', base64: audio.base64 });
        showToast(result.success ? 'WAV 已保存' : '已取消保存');
      } catch (error) { showToast(error.message); }
      finally { isExportingTune = false; }
    }

    function volume() {
      return 1.0;
    }

    function updateLoopModeUi() {
      var btn = document.getElementById('btn-loop-mode');
      var txt = document.getElementById('loop-mode-text');
      if (btn) btn.classList.toggle('active', isLooping);
      if (txt) txt.textContent = isLooping ? '沉浸连播' : '单次试听';
      var statusText = document.getElementById('status-text');
      if (statusText && playback.id && ['playing', 'buffering'].includes(playback.state)) {
        statusText.textContent = isLooping ? '正在连播' : '播放中';
      }
    }

    function toggleLoopMode() {
      isLooping = !isLooping;
      updateLoopModeUi();
      if (currentTune && playback.id) {
        studio('repeat', { id: currentTune.id, repeat: isLooping }).catch(function(error) { showToast(error.message); });
      }
      showToast(isLooping ? '已开启沉浸伴奏连播' : '已切换为单次试听');
    }

    async function playAudio(repeat) {
      if (!currentTune || starting) return;
      starting = true;
      var tune = currentTune;
      try {
        var request = await studio('beginPlayback');
        if (tune !== currentTune) return;
        var audio = renderedTune();
        var file = await studio('renderedAudio', {
          name: 'melody_' + crypto.randomUUID() + '.wav', base64: audio.base64
        });
        if (tune !== currentTune) return;
        await studio('play', { id: tune.id, title: tune.title, file: file, repeat: repeat, volume: volume(), request: request });
      } catch (error) { showToast(error.message || '无法播放乐曲'); }
      finally { starting = false; }
    }

    async function togglePlayback() {
      if (!currentTune || starting) return;
      var tune = currentTune;
      try {
        var active = await studio('state');
        if (tune !== currentTune) return;
        if (active.id === tune.id && active.state === 'paused') await studio('resume', { id: tune.id });
        else if (active.id === tune.id && active.state !== 'stopped') await studio('pause', { id: tune.id });
        else await playAudio(isLooping);
      } catch (error) { showToast(error.message); }
    }

    function formatTime(sec) {
      var seconds = Math.floor(sec || 0);
      return Math.floor(seconds / 60) + ':' + String(seconds % 60).padStart(2, '0');
    }

    async function syncPlayback() {
      playback = await studio('state');
      var tune = tunes.find(function(item) { return item.id === playback.id; });
      var active = playback.id && playback.state !== 'stopped';
      var selected = currentTune && playback.id === currentTune.id;
      var playing = selected && ['playing', 'buffering'].includes(playback.state);
      document.getElementById('play-icon').style.display = playing ? 'none' : 'block';
      document.getElementById('pause-icon').style.display = playing ? 'block' : 'none';
      var position = selected ? playback.position : 0;
      var duration = selected ? playback.duration : 0;
      document.getElementById('progress-fill').style.width = (duration ? position / duration * 100 : 0) + '%';
      document.getElementById('time-lbl').textContent = formatTime(position / 1000);

      var statusPill = document.getElementById('status-pill');
      var statusText = document.getElementById('status-text');
      var statusIcon = document.getElementById('status-icon');
      var targetState = playing ? 'playing' : (selected && playback.state === 'paused' ? 'paused' : 'idle');
      var currentState = statusPill ? statusPill.getAttribute('data-play-state') : null;

      if (playing) {
        if (statusText) statusText.textContent = isLooping ? '正在连播' : '播放中';
        if (statusPill) {
          statusPill.classList.add('playing');
          statusPill.classList.remove('paused');
        }
        if (statusIcon && currentState !== 'playing') {
          statusIcon.innerHTML = '<div class="sound-bars"><div class="sound-bar"></div><div class="sound-bar"></div><div class="sound-bar"></div><div class="sound-bar"></div></div>';
        }
      } else if (selected && playback.state === 'paused') {
        if (statusText) statusText.textContent = '已暂停';
        if (statusPill) {
          statusPill.classList.remove('playing');
          statusPill.classList.add('paused');
        }
        if (statusIcon && currentState !== 'paused') {
          statusIcon.innerHTML = '<svg viewBox="0 0 24 24" width="11" height="11" fill="currentColor"><rect x="6" y="5" width="4" height="14" rx="1"/><rect x="14" y="5" width="4" height="14" rx="1"/></svg>';
        }
      } else {
        if (statusText) statusText.textContent = '待机';
        if (statusPill) {
          statusPill.classList.remove('playing', 'paused');
        }
        if (statusIcon && currentState !== 'idle') {
          statusIcon.innerHTML = '<svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4.9 19.1C1 15.2 1 8.8 4.9 4.9"/><path d="M7.8 16.2c-2.3-2.3-2.3-6.1 0-8.5"/><circle cx="12" cy="12" r="2"/><path d="M16.2 7.8c2.3 2.3 2.3 6.1 0 8.5"/><path d="M19.1 4.9C23 8.8 23 15.2 19.1 19.1"/></svg>';
        }
      }
      if (statusPill) {
        statusPill.setAttribute('data-play-state', targetState);
      }

      var titleBars = document.getElementById('title-sound-bars');
      if (titleBars) {
        titleBars.style.opacity = playing ? '1' : '0';
      }
      var mainCard = document.getElementById('main-card');
      if (mainCard) {
        mainCard.classList.toggle('is-playing', playing);
      }

      if (selected && active) {
        isLooping = playback.repeat;
        updateLoopModeUi();
      }
    }

    // 乐谱渲染与界面更新
    // ═══════════════════════════════════════════════════════════════
    function selectTune(tune) {
      currentTune = tune;

      document.getElementById('cur-title').textContent = tune.title;
      document.getElementById('cur-desc').textContent = tune.description || '暂无意境说明';

      currentInst = tune.instrument === 'flute' ? 'dongxiao' : (tune.instrument || 'guzheng');
      updateInstrumentTabs(currentInst);

      currentBpm = tune.bpm || 76;
      document.getElementById('bpm-slider').value = currentBpm;
      document.getElementById('bpm-val').textContent = currentBpm + ' BPM';

      // 提取调号与节拍
      var meterMatch = tune.abc_code.match(/M:\s*([^\n\r]+)/i);
      var keyMatch = tune.abc_code.match(/K:\s*([^\n\r]+)/i);
      document.getElementById('cur-meter').textContent = (meterMatch ? meterMatch[1].trim() : '4/4') + ' 拍';
      document.getElementById('cur-key').textContent = (keyMatch ? keyMatch[1].trim() : 'C') + ' 调';
      document.getElementById('cur-inst-tag').textContent = INSTRUMENT_NAMES[currentInst] || '民乐';

      // 渲染五线谱矢量 SVG
      renderScore(tune.abc_code);

      renderLibrary();
    }

    function renderScore(abcCode) {
      var el = document.getElementById('sheet-canvas');
      el.innerHTML = '';
      try {
        ABCJS.renderAbc('sheet-canvas', abcCode, {
          responsive: 'resize',
          scale: 0.9,
          paddingtop: 4,
          paddingbottom: 4,
          paddingleft: 8,
          paddingright: 8,
          staffwidth: Math.min(390, window.innerWidth - 72)
        });
      } catch(e) {
        el.textContent = '乐谱渲染异常: ' + e.message;
      }
    }

    function updateInstrumentTabs(inst) {
      document.querySelectorAll('.inst-tab').forEach(function(btn) {
        btn.classList.toggle('active', btn.getAttribute('data-inst') === inst);
      });
      document.getElementById('cur-inst-tag').textContent = INSTRUMENT_NAMES[inst] || '民乐';
    }

    function renderLibrary() {
      var list = document.getElementById('library-list');
      list.innerHTML = '';

      tunes.forEach(function(tune) {
        var isCur = currentTune && currentTune.id === tune.id;
        var item = document.createElement('div');
        item.className = 'tune-item' + (isCur ? ' active' : '');

        var instName = INSTRUMENT_NAMES[tune.instrument] || '国风';
        item.innerHTML = [
          '<div class="tune-item-left">',
          '  <div class="tune-item-title">' + escapeHtml(tune.title) + '</div>',
          '  <div class="tune-item-meta">',
          '    <span>' + instName + '</span>',
          '    <span>·</span>',
          '    <span>' + (tune.bpm || 80) + ' BPM</span>',
          '  </div>',
          '</div>',
          '<div class="tune-item-ops">',
          '  <button class="small-icon-btn btn-play-tune" title="播放此曲">▶</button>',
          '  <button class="small-icon-btn btn-export-tune" title="导出 WAV" aria-label="导出 WAV"' + (isExportingTune ? ' disabled' : '') + '><svg viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"/><polyline points="7 10 12 15 17 10"/><line x1="12" y1="3" x2="12" y2="15"/></svg>导出</button>',
          '  <button class="small-icon-btn btn-del-tune" title="删除">✕</button>',
          '</div>'
        ].join('');

        item.querySelector('.tune-item-left').onclick = function() {
          selectTune(tune);
        };
        item.querySelector('.btn-play-tune').onclick = function(e) {
          e.stopPropagation();
          selectTune(tune);
          playAudio(isLooping);
        };
        item.querySelector('.btn-export-tune').onclick = function(e) {
          e.stopPropagation();
          exportTuneForRadio(tune);
        };
        item.querySelector('.btn-del-tune').onclick = function(e) {
          e.stopPropagation();
          deleteTune(tune.id);
        };

        list.appendChild(item);
      });
    }

    function escapeHtml(s) {
      return String(s || '').replace(/[&<>"']/g, function(c){
        return ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' })[c];
      });
    }

    // ═══════════════════════════════════════════════════════════════
    // 本地曲库与自动同步机制（确保进入即是最新、静默比对与下拉刷新）
    // ═══════════════════════════════════════════════════════════════

    function mergeWithPresets(userTunes) {
      if (!Array.isArray(userTunes)) userTunes = [];
      var existing = {};
      var res = [];
      for (var i = 0; i < userTunes.length; i++) {
        var t = userTunes[i];
        if (t && t.id && !existing[t.id]) {
          existing[t.id] = true;
          res.push(t);
        }
      }
      for (var j = 0; j < PRESET_TUNES.length; j++) {
        var p = PRESET_TUNES[j];
        if (!existing[p.id] && !suppressedPresets.includes(p.id)) {
          existing[p.id] = true;
          res.push(p);
        }
      }
      return res;
    }

    async function loadLibrary(showToastMsg) {
      try {
        var saved = await studio('tunes');
        var raw = JSON.stringify(saved);
        if (raw !== lastLibraryRaw) {
          lastLibraryRaw = raw;
          tunes = mergeWithPresets(saved);
          if (!currentTune || !tunes.some(function(tune) { return tune.id === currentTune.id; })) {
            var active = await studio('state');
            var selected = tunes.find(function(tune) { return tune.id === active.id; }) || tunes[0];
            if (selected) selectTune(selected);
          } else renderLibrary();
        }
        if (showToastMsg) showToast('曲库已刷新');
      } catch (error) { showToast(error.message); }
    }

    async function deleteTune(id) {
      if (tunes.length <= 1) { showToast('至少保留一首乐谱'); return; }
      try {
        if (PRESET_TUNES.some(function(tune) { return tune.id === id; })) {
          suppressedPresets.push(id);
          localStorage.setItem('studio_hidden_presets', JSON.stringify(suppressedPresets));
        } else {
          await studio('deleteTune', { id: id });
        }
        lastLibraryRaw = null;
        await loadLibrary(false);
        showToast('已删除乐谱');
      } catch (error) { showToast(error.message); }
    }

    async function requestAiMelody() {
      var prompt = document.getElementById('ai-prompt-input').value.trim();
      var inst = document.getElementById('ai-inst-select').value;
      if (!prompt) { showToast('请输入乐曲意境或主题'); return; }
      var button = document.getElementById('btn-submit-ai');
      button.disabled = true;
      try {
        await studio('ask', { prompt: '请创作一首完整的 ABC 乐曲。主题：' + prompt +
          '。推荐乐器：' + INSTRUMENT_NAMES[inst] + '。请调用 generate_melody 保存到灵动乐坊。' });
        closeAiModal();
        showToast('已提交到当前聊天，乐谱完成后会出现在曲库');
      } catch (error) { showToast(error.message); }
      finally { button.disabled = false; }
    }

    function openAiModal() { document.getElementById('ai-modal').classList.add('open'); }
    function closeAiModal() { document.getElementById('ai-modal').classList.remove('open'); }

    function openCodeModal(isCustom) {
      var modal = document.getElementById('code-modal');
      var titleInput = document.getElementById('custom-title-input');
      var codeArea = document.getElementById('custom-code-area');
      var modalTitle = document.getElementById('code-modal-title');

      if (isCustom) {
        modalTitle.textContent = '新建自定义乐谱';
        titleInput.value = '';
        titleInput.readOnly = false;
        codeArea.value = 'X:1\nT:新乐谱\nM:4/4\nL:1/4\nQ:1/4=80\nK:C\nC D E F | G A B c |]';
      } else if (currentTune) {
        modalTitle.textContent = '查看 ABC 源码';
        titleInput.value = currentTune.title;
        titleInput.readOnly = false;
        codeArea.value = currentTune.abc_code;
      }
      modal.classList.add('open');
    }
    function closeCodeModal() { document.getElementById('code-modal').classList.remove('open'); }

    async function saveCustomCode() {
      var title = document.getElementById('custom-title-input').value.trim() || '自创乐谱';
      var code = document.getElementById('custom-code-area').value.trim();
      if (!code) {
        showToast('ABC 代码不能为空');
        return;
      }

      var newTune = {
        title: title,
        instrument: currentInst,
        bpm: currentBpm,
        description: '用户自创或编辑乐谱',
        abc_code: code
      };

      try {
        var saved = await studio('saveTune', newTune);
        await loadLibrary(false);
        selectTune(saved);
        closeCodeModal();
        showToast('已保存乐谱《' + title + '》');
      } catch (error) { showToast(error.message); }
    }

    // 事件绑定与下拉刷新初始化
    // ═══════════════════════════════════════════════════════════════
    function initEvents() {
      document.getElementById('btn-play-pause').onclick = togglePlayback;
      document.getElementById('btn-loop-mode').onclick = toggleLoopMode;
      var statusPill = document.getElementById('status-pill');
      if (statusPill) {
        statusPill.onclick = togglePlayback;
      }
      updateLoopModeUi();
      document.getElementById('progress-track').onclick = function(event) {
        if (!currentTune || playback.id !== currentTune.id || !playback.duration) return;
        var rect = this.getBoundingClientRect();
        var pct = Math.max(0, Math.min(1, (event.clientX - rect.left) / rect.width));
        studio('seek', { id: currentTune.id, position: Math.round(pct * playback.duration) }).catch(function(error) { showToast(error.message); });
      };

      // 速度滑块（全宽）
      var bpmSlider = document.getElementById('bpm-slider');
      bpmSlider.oninput = function() {
        currentBpm = parseInt(this.value, 10);
        document.getElementById('bpm-val').textContent = currentBpm + ' BPM';
      };
      bpmSlider.onchange = function() {
        currentBpm = parseInt(this.value, 10);

      };

      // 乐器切换
      document.getElementById('inst-tabs').onclick = function(e) {
        var tab = e.target.closest('.inst-tab');
        if (!tab) return;
        var inst = tab.getAttribute('data-inst');
        if (inst === currentInst) return;
        currentInst = inst;
        updateInstrumentTabs(inst);

        showToast('已切换乐器: ' + (INSTRUMENT_NAMES[inst] || inst));
      };

      // AI 谱曲弹窗
      document.getElementById('btn-open-ai').onclick = openAiModal;
      document.getElementById('btn-close-ai').onclick = closeAiModal;
      document.getElementById('btn-submit-ai').onclick = requestAiMelody;

      // 查看代码 / 自定义乐谱
      document.getElementById('btn-view-code').onclick = function() { openCodeModal(false); };
      document.getElementById('btn-open-custom').onclick = function() { openCodeModal(true); };
      document.getElementById('btn-close-code').onclick = closeCodeModal;
      document.getElementById('btn-save-custom').onclick = saveCustomCode;

      // ═══════════════════════════════════════════════════════════════
      // 下拉刷新手势交互（Pull-to-Refresh）
      // ═══════════════════════════════════════════════════════════════
      var touchStartY = 0;
      var pullIndicator = document.getElementById('pull-indicator');
      var pullText = document.getElementById('pull-text');

      document.addEventListener('touchstart', function(e) {
        if (window.scrollY === 0 && e.touches && e.touches.length === 1) {
          touchStartY = e.touches[0].clientY;
        } else {
          touchStartY = 0;
        }
      }, { passive: true });

      document.addEventListener('touchmove', function(e) {
        if (!touchStartY || window.scrollY > 0 || !e.touches || !e.touches.length) return;
        var dist = e.touches[0].clientY - touchStartY;
        if (dist > 15) {
          pullIndicator.classList.add('pulling');
          if (dist >= 65) {
            pullText.textContent = '释放立即同步乐曲';
          } else {
            pullText.textContent = '下拉即可刷新乐库...';
          }
        }
      }, { passive: true });

      document.addEventListener('touchend', function(e) {
        if (!touchStartY) return;
        var endY = (e.changedTouches && e.changedTouches[0]) ? e.changedTouches[0].clientY : 0;
        var dist = endY - touchStartY;
        touchStartY = 0;

        if (dist >= 65 && window.scrollY === 0) {
          pullIndicator.classList.add('refreshing');
          pullText.textContent = '正在同步最新乐谱...';
          loadLibrary(true).finally(function() {
            setTimeout(function() {
              pullIndicator.classList.remove('refreshing', 'pulling');
            }, 300);
          });
        } else {
          pullIndicator.classList.remove('pulling');
        }
      });

      // ═══════════════════════════════════════════════════════════════
      // 每次切入/进入页面 100% 自动同步为最新
      // ═══════════════════════════════════════════════════════════════
      window.addEventListener('pageshow', function() { loadLibrary(false); });
      window.addEventListener('focus', function() { loadLibrary(false); });
      document.addEventListener('visibilitychange', function() {
        if (document.visibilityState === 'visible') {
          loadLibrary(false);
        }
      });

      setInterval(function() { loadLibrary(false); }, 3000);
      setInterval(function() { syncPlayback().catch(function(error) { showToast(error.message); }); }, 500);
    }

    // 启动
    initEvents();
    loadLibrary(false);

  })();
