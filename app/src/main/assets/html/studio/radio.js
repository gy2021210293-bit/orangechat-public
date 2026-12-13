  (function() {
  'use strict';
  var episodes = [];
  var currentEpisode = null;
  var selectedProgram = 'sleep';
  var loopMode = false;
  var playbackSpeed = Number(localStorage.getItem('radio_playback_speed') || '1.0');
  if (isNaN(playbackSpeed) || playbackSpeed < 0.5 || playbackSpeed > 2.0) {
    playbackSpeed = 1.0;
  }
  var backgroundRequest = 0;
  var loadedGroupId = null;
  var state = {};
  var emptyPlayer = document.getElementById('player-area').innerHTML;
  var PROGRAM_NAMES = { sleep: '晚安电台', truth: '较真电台', check: '上电自检' };
  var BACKGROUND_CHOICES = [
    { id: 'ai', title: 'AI 推荐' },
    { id: 'none', title: '关闭背景音' },
    { id: 'netease', title: '网易云搜索' },
    { id: 'melody', title: '乐坊新作品' }
  ];
  function showToast(message) { showCacheHint(message); }
  function fail(error) { showToast(error.message || '操作失败'); }
  function normalizeProgram(p) {
    if (!p) return 'truth';
    var s = String(p).toLowerCase().trim();
    if (s === 'sleep' || s === '晚安' || s === '哄睡') return 'sleep';
    if (s === 'check' || s === 'self_check' || s === 'power_check' || s === 'power_on_check' || s.indexOf('自检') !== -1 || s.indexOf('上电') !== -1) return 'check';
    return 'truth';
  }

  function showCacheHint(msg) {
    var el = document.getElementById('cache-hint');
    if (!el) return;
    el.textContent = msg;
    el.classList.add('show');
    setTimeout(function() { el.classList.remove('show'); }, 2200);
  }

  function selectProgram(program) {
    selectedProgram = normalizeProgram(program);
    hasEnded = false;
    document.querySelectorAll('.category-tab[data-program]').forEach(function(item) {
      item.classList.toggle('active', item.getAttribute('data-program') === selectedProgram);
    });
    applyProgramTheme();
    updateProgramView();
    renderHistory();
  }

  function updateProgramView() {
    document.body.classList.toggle('off-category', !!currentEpisode && normalizeProgram(currentEpisode.program) !== selectedProgram);
  }

  var ICONS_STAGE = {
    sleep: '<svg viewBox="0 0 64 64" fill="none" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="stageMoonGrad" x1="15%" y1="10%" x2="85%" y2="90%"><stop offset="0%" stop-color="#FFF9D6"/><stop offset="35%" stop-color="#FFDA66"/><stop offset="75%" stop-color="#FF9E3B"/><stop offset="100%" stop-color="#E86C20"/></linearGradient><linearGradient id="stageInnerGlow" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#FFFFFF" stop-opacity="0.9"/><stop offset="50%" stop-color="#FFE885" stop-opacity="0.25"/><stop offset="100%" stop-color="#D9631E" stop-opacity="0"/></linearGradient><linearGradient id="stageStarGrad" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#FFFFFF"/><stop offset="100%" stop-color="#FFDE82"/></linearGradient></defs><path d="M48 35.5 C46 48 34 56 22 53 C14 51 8 43 7 35 C6 24 13 14 24 9 C27 8 28 10 26 12 C18 19 17 32 23 40 C28 47 37 48 45 42 C47 40 49 41 48 35.5 Z" fill="url(#stageMoonGrad)"/><path d="M22 13 C16 19 15 30 20 38 C25 45 34 46 41 41 C33 44 24 41 20 34 C16 27 17 18 22 13 Z" fill="url(#stageInnerGlow)"/><path d="M45 13 C45 17.5 48 20.5 52.5 20.5 C48 20.5 45 23.5 45 28 C45 23.5 42 20.5 37.5 20.5 C42 20.5 45 17.5 45 13 Z" fill="url(#stageStarGrad)"/><circle cx="28" cy="22" r="1.5" fill="#FFFFFF" opacity="0.85"/></svg>',
    truth: '<svg viewBox="0 0 64 64" fill="none" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="stageLensGrad" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#8059c4"/><stop offset="50%" stop-color="#553a8a"/><stop offset="100%" stop-color="#3b2563"/></linearGradient><linearGradient id="stageGlassGrad" x1="10%" y1="10%" x2="90%" y2="90%"><stop offset="0%" stop-color="#ffffff" stop-opacity="0.95"/><stop offset="100%" stop-color="#e8d9ff" stop-opacity="0.5"/></linearGradient><linearGradient id="stageSparkGrad" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#FFA834"/><stop offset="100%" stop-color="#E8590C"/></linearGradient></defs><circle cx="28" cy="28" r="19" fill="url(#stageGlassGrad)" stroke="url(#stageLensGrad)" stroke-width="3"/><path d="M16 20 A 14 14 0 0 1 36 15" fill="none" stroke="#FFFFFF" stroke-width="2.5" stroke-linecap="round"/><path d="M42 42 L55 55" stroke="url(#stageLensGrad)" stroke-width="5.5" stroke-linecap="round"/><path d="M28 19 C28 23.5 30.5 25.5 35 25.5 C30.5 25.5 28 27.5 28 32 C28 27.5 25.5 25.5 21 25.5 C25.5 25.5 28 23.5 28 19 Z" fill="url(#stageSparkGrad)"/></svg>',
    check: '<svg viewBox="0 0 64 64" fill="none" xmlns="http://www.w3.org/2000/svg"><defs><linearGradient id="stageCheckGrad" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#8059c4"/><stop offset="50%" stop-color="#553a8a"/><stop offset="100%" stop-color="#3b2563"/></linearGradient><linearGradient id="stageCheckGlass" x1="10%" y1="10%" x2="90%" y2="90%"><stop offset="0%" stop-color="#ffffff" stop-opacity="0.95"/><stop offset="100%" stop-color="#e8d9ff" stop-opacity="0.5"/></linearGradient><linearGradient id="stageCheckBadge" x1="0%" y1="0%" x2="100%" y2="100%"><stop offset="0%" stop-color="#FFA834"/><stop offset="100%" stop-color="#E8590C"/></linearGradient></defs><circle cx="30" cy="30" r="21" fill="url(#stageCheckGlass)" stroke="url(#stageCheckGrad)" stroke-width="3"/><path d="M18 22 A 15 15 0 0 1 38 17" fill="none" stroke="#FFFFFF" stroke-width="2.5" stroke-linecap="round"/><path d="M38.5 21 A 13 13 0 1 1 21.5 21" fill="none" stroke="url(#stageCheckGrad)" stroke-width="3.5" stroke-linecap="round"/><line x1="30" y1="13" x2="30" y2="23" stroke="url(#stageCheckGrad)" stroke-width="3.5" stroke-linecap="round"/><circle cx="45" cy="45" r="9" fill="url(#stageCheckBadge)"/><path d="M41 45 L43.8 47.8 L49 42.5" fill="none" stroke="#FFFFFF" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>'
  };

  var ICONS_LIST = {
    sleep: '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79z"/></svg>',
    truth: '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><path d="m21 21-4.35-4.35"/><circle cx="11" cy="11" r="2"/></svg>',
    check: '<svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round"><path d="M18.36 6.64a9 9 0 1 1-12.73 0"/><line x1="12" y1="2" x2="12" y2="12"/></svg>'
  };

  var PROGRAM_LABELS = {
    sleep: '今晚，挑一段声音慢慢放松',
    truth: '理性深聊，听点较真而透彻的',
    check: '上电自检，状态就绪，随时开聊'
  };
  var hasEnded = false;

  function paintStatus() {
    var st = document.getElementById('status-text');
    var sl = document.getElementById('sky-label');
    var sky = document.getElementById('sky');

    var isPlaying = !!(state.id && ['playing', 'buffering'].includes(state.state));
    var isPaused = !!(state.id && state.state === 'paused');

    if (isPlaying) {
      if (st) st.textContent = '播放中';
      if (sl) sl.textContent = '电台正在陪你收听这一期节目';
      if (sky) sky.classList.add('playing');
    } else if (isPaused) {
      if (st) st.textContent = '已暂停';
      if (sl) sl.textContent = '暂停一下，主持人等你回来';
      if (sky) sky.classList.remove('playing');
    } else if (hasEnded) {
      if (st) st.textContent = '本期结束';
      if (sl) sl.textContent = '感谢收听，下一期再见 ✦';
      if (sky) sky.classList.remove('playing');
    } else {
      if (st) st.textContent = '待机';
      if (sl) sl.textContent = PROGRAM_LABELS[selectedProgram] || '';
      if (sky) sky.classList.remove('playing');
    }
  }

  function applyProgramTheme() {
    var isSleep = selectedProgram === 'sleep';
    document.body.setAttribute('data-theme', isSleep ? 'night' : 'day');
    var stageSvg = ICONS_STAGE[selectedProgram] || ICONS_STAGE.sleep;
    document.getElementById('sky-moon').innerHTML = stageSvg;
    var emptyIcon = document.getElementById('empty-icon');
    if (emptyIcon) emptyIcon.innerHTML = stageSvg;
    paintStatus();
  }

  function escapeHtml(value) {
    return String(value || '').replace(/[&<>"']/g, function(ch) { return ({ '&':'&amp;', '<':'&lt;', '>':'&gt;', '"':'&quot;', "'":'&#39;' })[ch]; });
  }

  var TIMER_OPTIONS = [
    { label: '5分钟', seconds: 5 * 60 },
    { label: '10分钟', seconds: 10 * 60 },
    { label: '15分钟', seconds: 15 * 60 },
    { label: '20分钟', seconds: 20 * 60 },
    { label: '30分钟', seconds: 30 * 60 },
    { label: '60分钟', seconds: 60 * 60 }
  ];

  function formatSpeed(speed) {
    var num = Math.round(speed * 10) / 10;
    return num.toFixed(1) + 'x';
  }

  function updateSpeedUI() {
    var formatted = formatSpeed(playbackSpeed);
    var numStr = (Math.round(playbackSpeed * 10) / 10).toFixed(1);
    var speedBtn = document.getElementById('speed-btn');
    var speedText = document.getElementById('speed-text');
    if (speedText) speedText.textContent = formatted;
    if (speedBtn) speedBtn.classList.toggle('active', Math.abs(playbackSpeed - 1.0) >= 0.05);

    var numDisplay = document.getElementById('speed-display-num');
    if (numDisplay) numDisplay.textContent = numStr;

    var slider = document.getElementById('speed-slider');
    if (slider) {
      if (!slider.dataset.dragging) slider.value = Math.round(playbackSpeed * 10);
      slider.setAttribute('aria-valuetext', formatted);
    }

    var minus = document.getElementById('speed-minus');
    var plus = document.getElementById('speed-plus');
    if (minus) minus.disabled = playbackSpeed <= 0.5;
    if (plus) plus.disabled = playbackSpeed >= 2.0;

    document.querySelectorAll('.speed-chip').forEach(function(btn) {
      var target = Number(btn.dataset.speed).toFixed(1);
      btn.classList.toggle('active', target === numStr);
    });
  }

  function applySpeed(newSpeed) {
    if (typeof newSpeed !== 'number' || isNaN(newSpeed)) return;
    var clamped = Math.min(2.0, Math.max(0.5, Math.round(newSpeed * 10) / 10));
    playbackSpeed = clamped;
    localStorage.setItem('radio_playback_speed', String(clamped));
    updateSpeedUI();
    if (loadedGroupId) {
      studio('speed', { id: loadedGroupId, speed: clamped }).catch(fail);
    }
  }

  function showSpeedModal() {
    var dialog = document.getElementById('radio-speed-modal');
    if (!dialog) return;
    updateSpeedUI();
    if (typeof dialog.showModal === 'function') {
      dialog.showModal();
    } else {
      dialog.setAttribute('open', '');
    }
  }

  function formatTime(seconds) {
    var m = Math.floor(seconds / 60);
    var s = seconds % 60;
    return ('0' + m).slice(-2) + ':' + ('0' + s).slice(-2);
  }

  function renderPlayer() {
    if (!currentEpisode) return;
    var emptyCard = document.getElementById('empty-card');
    if (emptyCard) emptyCard.style.display = 'none';


    var html = '';
    html += '<div class="card player-card">';
    html += '  <div class="audio-info">';
    html += '    <div class="seg-label" id="seg-label">' + escapeHtml(currentEpisode ? currentEpisode.title : '') + '</div>';
    html += '  </div>';

    // 自定义播放器
    html += '  <div class="custom-player">';
    html += '    <button class="play-btn" id="play-btn" aria-label="播放/暂停"><svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg></button>';
    html += '    <div class="progress-wrap">';
    html += '      <div class="progress-bar"><input type="range" min="0" max="1000" value="0" class="progress-input" id="progress-fill" aria-label="整期节目进度"></div>';
    html += '      <div class="time-info"><span id="current-time">00:00</span><span id="duration">00:00</span></div>';
    html += '    </div>';
    html += '  </div>';


    // 循环播放按钮 + 稿件按钮 + 倍速按钮（放右侧，单行不折行）
    html += '  <div class="player-control-row">';
    html += '    <div class="loop-toggle' + (loopMode ? ' active' : '') + '" id="loop-btn">';
    html += '      <span class="loop-dot"></span>';
    html += '      <span id="loop-text">循环播放</span>';
    html += '    </div>';
    html += '    <div class="loop-toggle" id="script-btn">';
    html += '      <svg class="inline-icon" viewBox="0 0 24 24" width="13" height="13" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg>';
    html += '      <span>稿件</span>';
    html += '    </div>';
    html += '    <div class="loop-toggle' + (Math.abs(playbackSpeed - 1.0) >= 0.05 ? ' active' : '') + '" id="speed-btn">';
    html += '      <span id="speed-text">' + formatSpeed(playbackSpeed) + '</span>';
    html += '    </div>';
    html += '  </div>';

    // 定时器
    html += '  <div class="timer-section">';
    html += '    <span class="timer-title">定时</span>';
    for (var t = 0; t < TIMER_OPTIONS.length; t++) {
      html += '    <button class="timer-btn" data-seconds="' + TIMER_OPTIONS[t].seconds + '">';
      html += '      ' + TIMER_OPTIONS[t].label;
      html += '    </button>';
    }
    html += '    <div class="timer-display" id="timer-display" style="display:none;"></div>';
    html += '  </div>';

    var background = currentEpisode && currentEpisode.background ? currentEpisode.background : { type: 'none' };
    var recommendation = background.type === 'netease'
      ? (background.songName || '网易云歌曲') + (background.artist ? ' · ' + background.artist : '')
      : background.type === 'melody' ? (background.melodyTitle || '乐坊作曲') : '不配乐';
    html += '  <div class="bg-audio-panel">';
    html += '    <div class="bg-title">本期背景音乐</div>';
    html += '    <div class="bg-settings">';
    html += '    <div class="bg-setting-row"><span>AI 推荐</span><span>' + escapeHtml(recommendation) + '</span></div>';
    html += '    <div class="bg-setting-row"><span id="radio-bg-label">配乐来源</span>';
    html += '      <button type="button" class="bg-select" id="radio-bg-choice" aria-haspopup="dialog" aria-labelledby="radio-bg-label radio-bg-choice"></button></div>';
    html += '    <div id="radio-bg-picker"></div>';
    html += '    <div class="bg-setting-row"><label for="radio-bg-volume">背景音音量</label><div class="bg-vol-row">';
    html += '      <input type="range" min="0" max="100" value="25" class="bg-vol-slider" id="radio-bg-volume"><span class="bg-vol-val" id="radio-bg-volume-value">25%</span></div>';
    html += '    </div>';
    html += '    </div>';
    html += '  </div>';

    html += '</div>';
    document.getElementById('player-area').innerHTML = html;

    initRadioBackgroundUI();


    document.getElementById('play-btn').onclick = togglePlayback;
    var seek = document.getElementById('progress-fill');
    seek.oninput = function() { paintProgress(this); };
    seek.onpointerdown = function() { this.dataset.dragging = 'true'; };
    seek.onpointercancel = seek.onpointerup = function() { delete this.dataset.dragging; };
    seek.onchange = function() {
      if (state.id !== loadedGroupId || !state.duration || state.state === 'stopped') return;
      studio('seek', { id: loadedGroupId, position: Math.round(this.value * state.duration / 1000) }).catch(fail);
    };
    document.getElementById('loop-btn').onclick = function() {
      loopMode = !loopMode;
      this.classList.toggle('active', loopMode);
      studio('repeat', { id: loadedGroupId, repeat: loopMode }).catch(fail);
    };
    var speedBtn = document.getElementById('speed-btn');
    if (speedBtn) speedBtn.onclick = function() { showSpeedModal(); };
    document.getElementById('script-btn').onclick = function() { showScriptModal(currentEpisode); };
    document.querySelectorAll('.timer-btn').forEach(function(button) {
      button.onclick = function() {
        if (state.id !== loadedGroupId || state.state === 'stopped') {
          showToast('请先播放节目');
          return;
        }
        var seconds = this.classList.contains('active') ? 0 : Number(this.dataset.seconds);
        studio('timer', { id: loadedGroupId, seconds: seconds }).then(updateState).catch(fail);
      };
    });
    paintState();
  }

  function loadAndPlayGroup(gid, episode) {
    if (loadedGroupId !== gid) ++backgroundRequest;
    loadedGroupId = gid;
    currentEpisode = episode;
    hasEnded = false;
    loopMode = state.id === gid ? state.repeat : false;
    updateProgramView();
    renderPlayer();
    renderHistory();
  }

  async function togglePlayback() {
    var episode = currentEpisode;
    if (!episode) return;
    hasEnded = false;
    var id = episode.group_id;
    var button = document.getElementById('play-btn');
    button.disabled = true;
    try {
      var active = await studio('state');
      if (episode !== currentEpisode) return;
      if (active.id === id && active.state === 'paused') {
        await studio('resume', { id: id });
      } else if (active.id === id && active.state !== 'stopped') {
        await studio('pause', { id: id });
      } else {
        var request = await studio('beginPlayback');
        var background = await prepareBackground(episode);
        if (episode !== currentEpisode) return;
        await studio('play', { id: id, title: episode.title, repeat: loopMode, background: background, request: request, speed: playbackSpeed });
      }
      await updateState();
    } catch (error) { fail(error); }
    finally { button.disabled = false; }
  }

  function paintProgress(input) {
    input.parentElement.style.setProperty('--played', input.value / 10 + '%');
  }

  function paintState() {
    paintStatus();
    if (!currentEpisode) return;
    var active = state.id === loadedGroupId;
    var playing = active && ['playing', 'buffering'].includes(state.state);
    var duration = (active && state.duration) || currentEpisode.duration_ms;
    var position = active ? state.position : 0;
    var progress = document.getElementById('progress-fill');
    progress.disabled = !active || state.state === 'stopped';
    if (!progress.dataset.dragging || progress.disabled) {
      progress.value = duration ? Math.round(position * 1000 / duration) : 0;
      paintProgress(progress);
    }
    document.getElementById('play-btn').innerHTML = playing
      ? '<svg viewBox="0 0 24 24"><path d="M6 19h4V5H6v14zm8-14v14h4V5h-4z"/></svg>'
      : '<svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg>';
    document.getElementById('current-time').textContent = formatTime(Math.floor(position / 1000));
    document.getElementById('duration').textContent = formatTime(Math.floor(duration / 1000));
    if (active && state.state !== 'stopped') {
      loopMode = state.repeat;
      document.getElementById('loop-btn').classList.toggle('active', loopMode);
    }
    var timer = document.getElementById('timer-display');
    var remaining = active ? Math.max(0, Math.ceil(state.timerRemaining / 1000)) : 0;
    timer.style.display = remaining ? 'block' : 'none';
    timer.textContent = remaining ? '剩余 ' + formatTime(remaining) : '';
    document.querySelectorAll('.timer-btn').forEach(function(button) {
      button.classList.toggle('active', !!remaining && Number(button.dataset.seconds) === state.timerSeconds);
    });
    updateSpeedUI();
  }

  async function updateState() {
    var prev = state;
    state = await studio('state');
    var wasActive = !!(prev && prev.id && ['playing', 'buffering'].includes(prev.state));
    if (wasActive && state.state === 'stopped') {
      var stillExists = episodes.some(function(item) { return item.group_id === loadedGroupId; });
      hasEnded = stillExists;
    } else if (state.id && ['playing', 'buffering', 'paused'].includes(state.state)) {
      hasEnded = false;
    }
    paintState();
  }

  function backgroundVolume() {
    return Number(localStorage.getItem('radio_background_volume') || '25') / 100;
  }

  async function prepareBackground(episode) {
    var background = episode.background;
    var manual = background.selectedType && background.selectedType !== 'ai';
    var type = manual ? background.selectedType : background.type;
    try {
      if (type === 'netease') {
        return { songId: manual ? background.selectedSong.id : background.songId, volume: backgroundVolume() };
      }
      if (type === 'melody') {
        var tune = manual
          ? (await studio('tunes')).find(function(item) { return item.id === background.selectedMelodyId; })
          : { abc_code: background.melodyAbc, instrument: background.melodyInstrument, bpm: background.melodyBpm };
        if (!tune) throw new Error('该作品已从曲库移除');
        var audio = renderStudioScore(tune.abc_code, tune.instrument, tune.bpm);
        var file = await studio('renderedAudio', {
          name: 'radio_' + crypto.randomUUID() + '.wav', base64: audio.base64
        });
        return { file: file, volume: backgroundVolume() };
      }
    } catch (error) {
      showToast('背景音暂不可用，继续播放节目。' + (error.message || ''));
    }
    return { volume: backgroundVolume() };
  }

  async function applyBackground(episode) {
    var revision = ++backgroundRequest;
    var source = await prepareBackground(episode);
    if (revision === backgroundRequest) {
      await studio('radioBackground', Object.assign({ id: episode.group_id }, source));
    }
  }

  function showBackgroundChoices(title, options, selected, onSelect) {
    var dialog = document.getElementById('bg-choice-modal');
    var list = document.getElementById('bg-choice-list');
    document.getElementById('bg-choice-title').textContent = title;
    list.textContent = '';
    options.forEach(function(option) {
      var button = document.createElement('button');
      button.type = 'button';
      button.className = 'bg-option';
      button.textContent = option.title;
      button.setAttribute('aria-pressed', String(option.id === selected));
      button.onclick = function() {
        dialog.close();
        onSelect(option);
      };
      list.appendChild(button);
    });
    dialog.showModal();
    list.scrollTop = 0;
    var current = list.querySelector('[aria-pressed="true"]');
    if (current) current.focus();
  }

  document.getElementById('bg-choice-modal').onclick = function(event) {
    if (event.target === this) this.close();
  };

  function initRadioBackgroundUI() {
    var episode = currentEpisode;
    var choice = document.getElementById('radio-bg-choice');
    var picker = document.getElementById('radio-bg-picker');
    var volume = document.getElementById('radio-bg-volume');
    var background = episode.background;
    var source = BACKGROUND_CHOICES.find(function(option) {
      return option.id === background.selectedType;
    }) || BACKGROUND_CHOICES[0];
    choice.textContent = source.title;
    volume.value = backgroundVolume() * 100;
    document.getElementById('radio-bg-volume-value').textContent = volume.value + '%';
    volume.oninput = function() {
      localStorage.setItem('radio_background_volume', this.value);
      document.getElementById('radio-bg-volume-value').textContent = this.value + '%';
      studio('backgroundVolume', { id: episode.group_id, volume: backgroundVolume() }).catch(fail);
    };
    async function save(selection) {
      var revision = ++backgroundRequest;
      await studio('selectBackground', Object.assign({ id: episode.group_id }, selection));
      if (revision !== backgroundRequest) return;
      Object.assign(background, selection);
      if (episode !== currentEpisode) return;
      var active = await studio('state');
      if (revision === backgroundRequest && active.id === episode.group_id && active.state !== 'stopped') await applyBackground(episode);
    }
    async function showPicker(type, changed) {
      picker.innerHTML = '';
      if (type === 'netease') {
        picker.innerHTML = '<div class="bg-setting-row"><label for="radio-song-query">歌曲</label>' +
          '<div class="bg-track-row"><input id="radio-song-query" class="bg-select" placeholder="搜索网易云"><button class="bg-btn">搜索</button></div>' +
          '<div class="bg-song-results"></div></div>';
        var list = picker.querySelector('.bg-song-results');
        if (background.selectedType === type) list.textContent = background.selectedSong.name;
        picker.querySelector('button').onclick = async function() {
          try {
            var results = await studio('searchSongs', { query: picker.querySelector('input').value });
            list.innerHTML = '';
            results.forEach(function(song) {
              var button = document.createElement('button');
              button.className = 'bg-btn';
              button.textContent = song.name + ' · ' + song.artists;
              button.onclick = function() {
                save({ selectedType: type, selectedSong: song }).then(function() {
                  list.textContent = song.name;
                }).catch(fail);
              };
              list.appendChild(button);
            });
            if (!results.length) list.textContent = '未找到歌曲';
          } catch (error) { fail(error); }
        };
      } else if (type === 'melody') {
        picker.innerHTML = '<div class="bg-setting-row"><span id="radio-melody-label">乐坊作品</span>' +
          '<button type="button" class="bg-select" id="radio-melody-choice" aria-haspopup="dialog" aria-labelledby="radio-melody-label radio-melody-choice"></button></div>';
        var button = picker.querySelector('button');
        button.textContent = '正在读取作品…';
        button.disabled = true;
        var tunes = await studio('tunes').catch(function(error) {
          button.textContent = '读取作品失败';
          throw error;
        });
        if (!button.isConnected) return;
        var selected = background.selectedType === type
          ? tunes.find(function(tune) { return tune.id === background.selectedMelodyId; }) : null;
        button.textContent = selected ? selected.title : tunes.length ? '选择作品' : '暂无作品';
        button.disabled = !tunes.length;
        button.onclick = function() {
          showBackgroundChoices('乐坊作品', tunes, selected && selected.id, function(tune) {
            selected = tune;
            button.textContent = tune.title;
            save({ selectedType: type, selectedMelodyId: tune.id }).catch(fail);
          });
        };
      } else if (changed) {
        await save({ selectedType: type });
      }
    }
    choice.onclick = function() {
      showBackgroundChoices('配乐来源', BACKGROUND_CHOICES, source.id, function(option) {
        if (source === option) return;
        source = option;
        choice.textContent = option.title;
        showPicker(option.id, true).catch(fail);
      });
    };
    showPicker(source.id, false).catch(fail);
  }

  var episodeSnapshot = '';
  async function refresh() {
    var loaded = await studio('episodes');
    var snapshot = JSON.stringify(loaded);
    if (snapshot === episodeSnapshot) return;
    var firstLoad = !episodes.length;
    episodeSnapshot = snapshot;
    episodes = loaded;
    if (currentEpisode && !episodes.some(function(item) { return item.group_id === loadedGroupId; })) {
      currentEpisode = null;
      loadedGroupId = null;
      ++backgroundRequest;
      document.getElementById('player-area').innerHTML = emptyPlayer;
      applyProgramTheme();
      updateProgramView();
    }
    if (!currentEpisode) {
      var episode = firstLoad
        ? episodes.find(function(item) { return item.group_id === state.id; }) || episodes[0]
        : episodes.find(function(item) { return normalizeProgram(item.program) === selectedProgram; });
      if (episode) {
        if (firstLoad) selectProgram(episode.program);
        loadAndPlayGroup(episode.group_id, episode);
        return;
      }
    }
    renderHistory();
  }
  function showScriptModal(episode) {
    var modal = document.getElementById('script-modal');
    var titleEl = document.getElementById('script-title');
    var bodyEl = document.getElementById('script-body');
    if (!modal || !episode) return;
    titleEl.textContent = (episode.title || '节目稿件') + ' · ' + (PROGRAM_NAMES[normalizeProgram(episode.program)] || '稿件');
    var script = (episode.script || '').trim();
    bodyEl.textContent = script || '这一期没有可查看的稿件。';
    modal.classList.add('show');
    bodyEl.scrollTop = 0;
    document.body.style.overflow = 'hidden';
  }

  function hideScriptModal() {
    var modal = document.getElementById('script-modal');
    if (modal) modal.classList.remove('show');
    document.body.style.overflow = '';
  }

  function isScriptModalOpen() {
    var modal = document.getElementById('script-modal');
    return !!(modal && modal.classList.contains('show'));
  }

  (function initSpeedModal() {
    var dialog = document.getElementById('radio-speed-modal');
    if (!dialog) return;
    dialog.addEventListener('click', function(e) {
      if (e.target === dialog) dialog.close();
    });
    var minus = document.getElementById('speed-minus');
    if (minus) {
      minus.onclick = function() {
        applySpeed(playbackSpeed - 0.1);
      };
    }
    var plus = document.getElementById('speed-plus');
    if (plus) {
      plus.onclick = function() {
        applySpeed(playbackSpeed + 0.1);
      };
    }
    var slider = document.getElementById('speed-slider');
    if (slider) {
      slider.onpointerdown = function() { this.dataset.dragging = 'true'; };
      slider.onpointercancel = slider.onpointerup = function() { delete this.dataset.dragging; };
      slider.oninput = function() {
        applySpeed(Number(this.value) / 10);
      };
    }
    document.querySelectorAll('.speed-chip').forEach(function(btn) {
      btn.onclick = function() {
        applySpeed(Number(this.dataset.speed));
      };
    });
  })();

  (function initScriptModal() {
    document.addEventListener('click', function(e) {
      var modal = document.getElementById('script-modal');
      if (!modal || !modal.classList.contains('show')) return;
      if (e.target === modal || e.target.closest('#script-close')) hideScriptModal();
    });
  })();

  function showReview(episode) {
    var dialog = document.getElementById('radio-review');
    var form = document.getElementById('radio-review-form');
    var rating = document.getElementById('radio-review-rating');
    var comment = document.getElementById('radio-review-comment');
    var save = document.getElementById('radio-review-save');
    var selectedRating = Number(episode.rating || 0);
    document.getElementById('radio-review-title').textContent = episode.title;
    comment.value = episode.comment || '';

    function paintRating() {
      rating.innerHTML = '';
      for (var i = 1; i <= 5; i++) {
        var star = document.createElement('button');
        star.type = 'button';
        star.className = 'radio-star' + (i <= selectedRating ? ' filled' : '');
        star.setAttribute('role', 'radio');
        star.setAttribute('aria-label', i + ' 星');
        star.setAttribute('aria-checked', String(i === selectedRating));
        star.dataset.value = i;
        star.innerHTML = '<svg viewBox="0 0 24 24" width="30" height="30" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linejoin="round"><path d="m12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2L12 17.3l-5.6 2.9 1.1-6.2L3 9.6l6.2-.9z"/></svg>';
        star.onclick = function() { selectedRating = Number(this.dataset.value); paintRating(); };
        rating.appendChild(star);
      }
    }
    paintRating();
    document.getElementById('radio-rating-clear').onclick = function() { selectedRating = 0; paintRating(); };

    form.onsubmit = async function(event) {
      event.preventDefault();
      save.disabled = true;
      try {
        await studio('saveRadioReview', {
          id: episode.group_id, rating: selectedRating, comment: comment.value
        });
        dialog.close();
        await refresh();
        showToast('已保存评价');
      } catch (error) { fail(error); }
      finally { save.disabled = false; }
    };
    dialog.showModal();
  }

  // ========== 历史列表 ==========
  var historyPage = 0;
  function renderHistory() {
    if (!episodes.length) {
      document.getElementById('history-section').style.display = 'none';
      return;
    }
    document.getElementById('history-section').style.display = 'block';
    document.getElementById('history-title').textContent = (PROGRAM_NAMES[selectedProgram] || '节目') + '节目单';
    var visibleEpisodes = episodes.filter(function(episode) {
      return normalizeProgram(episode.program) === selectedProgram;
    });
    var html = '';
    if (!visibleEpisodes.length) {
      historyPage = 0;
      html = '<div class="small" style="padding:8px 2px 14px;">「' + escapeHtml(PROGRAM_NAMES[selectedProgram] || '节目') + '」栏目还没有节目</div>';
      document.getElementById('history-items').innerHTML = html;
      return;
    }
    var pageSize = 8;
    var pageCount = Math.ceil(visibleEpisodes.length / pageSize);
    historyPage = Math.max(0, Math.min(historyPage, pageCount - 1));
    var pageEpisodes = visibleEpisodes.slice(historyPage * pageSize, (historyPage + 1) * pageSize);
    for (var j = 0; j < pageEpisodes.length; j++) {
      var episode = pageEpisodes[j];
      var timeStr = new Date(episode.created_at).toLocaleString();
      var progKey = normalizeProgram(episode.program);
      var progIcon = ICONS_LIST[progKey] || ICONS_LIST.sleep;
      html += '<div class="history-item" data-gid="' + escapeHtml(episode.group_id) + '">';
      html += '<span class="h-icon">' + progIcon + '</span>';
      html += '<div class="history-copy"><span class="h-name">' + escapeHtml(episode.title) + '</span>';
      var feedback = (episode.rating ? ' · ' + episode.rating + ' 星' : '') + (episode.comment ? ' · 有短评' : '');
      html += '<div class="h-time">' + escapeHtml(timeStr + feedback) + '</div></div>';
      html += '<button type="button" class="h-icon play review-open" aria-label="评价和管理节目" title="评价和管理节目"><svg viewBox="0 0 24 24" width="15" height="15" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="m12 3 2.8 5.7 6.2.9-4.5 4.4 1.1 6.2L12 17.3l-5.6 2.9 1.1-6.2L3 9.6l6.2-.9z"/></svg></button>';
      if ((episode.script || '').trim()) {
        html += '<span class="h-icon play script-open" data-gid="' + escapeHtml(episode.group_id) + '" title="查看稿件"><svg viewBox="0 0 24 24" width="14" height="14" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="8" y1="13" x2="16" y2="13"/><line x1="8" y1="17" x2="13" y2="17"/></svg></span>';
      }
      html += '<button type="button" class="h-icon play delete-open" aria-label="删除节目" title="删除节目"><svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 6h18M8 6V4h8v2M19 6l-1 14H6L5 6M10 10v6M14 10v6"/></svg></button>';
      html += '</div>';
    }
    if (pageCount > 1) {
      html += '<div class="history-pagination"><button class="bg-btn" id="history-prev" ' + (historyPage === 0 ? 'disabled' : '') + '>上一页</button>';
      html += '<span>' + (historyPage + 1) + ' / ' + pageCount + '</span><button class="bg-btn" id="history-next" ' + (historyPage + 1 >= pageCount ? 'disabled' : '') + '>下一页</button></div>';
    }
    document.getElementById('history-items').innerHTML = html;
    var prev = document.getElementById('history-prev');
    var next = document.getElementById('history-next');
    if (prev) prev.onclick = function() { historyPage--; renderHistory(); };
    if (next) next.onclick = function() { historyPage++; renderHistory(); };
    document.querySelectorAll('.history-item .script-open').forEach(function(el) {
      el.addEventListener('click', function(e) {
        e.stopPropagation();
        var gid = this.getAttribute('data-gid');
        var selected = episodes.filter(function(item) { return item.group_id === gid; })[0];
        if (selected) showScriptModal(selected);
      });
    });
    document.querySelectorAll('.history-item').forEach(function(el) {
      el.addEventListener('click', async function(event) {
        var gid = this.getAttribute('data-gid');
        var selected = episodes.filter(function(item) { return item.group_id === gid; })[0];
        if (!selected) return;
        if (event.target.closest('.review-open')) showReview(selected);
        else if (event.target.closest('.delete-open')) {
          if (!window.confirm('删除《' + selected.title + '》？音频、稿件和评价都会删除。')) return;
          try {
            if (gid === loadedGroupId) {
              currentEpisode = null;
              loadedGroupId = null;
              hasEnded = false;
            }
            await studio('deleteEpisode', { id: gid });
            hasEnded = false;
            await updateState();
            await refresh();
            showToast('已删除节目');
          } catch (error) { fail(error); }
        }
        else { loadAndPlayGroup(gid, selected); togglePlayback(); }
      });
    });
  }


  document.querySelectorAll('.category-tab').forEach(function(button) {
    button.onclick = function() { historyPage = 0; selectProgram(this.dataset.program); };
  });
  updateState().then(refresh).catch(fail);
  setInterval(function() { updateState().catch(fail); }, 500);
  setInterval(function() { refresh().catch(fail); }, 3000);
  })();
