# 灵动乐坊 1.2.3 音色来源

## 古筝（guzheng）

- 古筝录音：nanliu_music 的 [GUZHENG - instrument - Single Note - Sound](https://freesound.org/people/nanliu_music/sounds/847157/)，作者标注为传统古筝录音，CC0 1.0。取 Freesound 可公开访问的 HQ MP3 试听流，核对基频后仅保留录音中可确认的两个音高（C3、A3）；不把泛音误当成额外音符。
- 处理脚本 `scripts/build_guzheng_sample_bank.py` 记录古筝切片位置；生成时转为 24 kHz / PCM16、转单声道、去掉段首静音并在尾端淡出。播放时最近采样移调，速度/音量仍由乐谱时值和力度控制，不额外叠加合成混响。
- Freesound 提供的 HQ 试听流为 MP3 转码版本，因此音质低于原始 WAV。钢琴与琵琶维持原有更高质量采样来源。

## 古典钢琴（piano）

- 录音：Alexander Holm，Salamander Grand Piano v3。
- 原始项目：https://github.com/sfzinstruments/SalamanderGrandPiano
- 本次下载的 MP3 分发：https://github.com/Tonejs/audio/tree/master/salamander
- 许可：Creative Commons Attribution 3.0 Unported（CC BY 3.0），全文随包见 `licenses/Salamander-CC-BY-3.0.txt`。
- 选取 30 个实录音高（A0–C8，按小三度间隔），单力度层；不是原库的全部 16 层力度版本。播放相邻音时对最近采样移调，按 MIDI 力度调整音量，松键后衰减。
- 处理：使用左声道，转为 24 kHz / PCM16，去掉录音前导静音，按音区保留至多 4/6/8 秒，尾端淡出。没有另外合成击槌或琴体共鸣。

## 琵琶（pipa）

- 录音数据：PipaSet preview v1，Yuancheng Wang、Yuyang Jing、Wei Wei、Dorian Cazau、Olivier Adam、Qiao Wang。
- 发布记录与许可：https://zenodo.org/records/6760047 （DOI: 10.5281/zenodo.6760047，元数据许可 CC BY 4.0）。
- 原始归档：`Preview_pipaset_v1.rar`，公开记录的 MD5 为 `6778fba1863800edd2ee5e9c9d33e765`。本次通过 HTTP Range 只提取选定条目，每个条目由归档解码器检查，不声称核对过完整归档的 MD5。
- 使用其中 Material/mono_str* 的单音录音；选择 15 个音高 A2–D6。原文件名的八度标记较标准 MIDI 高两组，音高映射按实测基频核对，不能直接按文件名的八度播放。
- 根据单音起音后的基频谱峰测量校准音分偏差（不是照抄文件名中的标记）；取左声道、转为 24 kHz / PCM16、去前导静音、最长保留三秒并淡出。播放时最近采样移调、调整力度并在音符结束后止音。不把每个长音自动改成轮指。
- 许可全文随包见 `licenses/PipaSet-CC-BY-4.0.txt`。来源为单音录音，不使用原演奏曲目的整段音轨。

## 合并管乐与历史兼容

- `piano` 使用上述实录古典钢琴；旧 `electric_piano` / 电子琴曲目会映射到古典钢琴。
- 洞箫与暖调长笛合并为“箫笛”（柔和管乐合成音色），保留原 dongxiao 合成器；旧 `flute` 标识兼容映射到相同音色。竹笛 `dizi` 保留原合成音色。
- 不新增 AI 工具。

## 构建与验证边界

- `sample-provenance.json` 记录逐文件 SHA-256、音高与处理参数；`scripts/build_sample_banks.py` 可重建钢琴/琵琶，`scripts/build_guzheng_sample_bank.py` 可重建古筝银行。
- `ui/js/instrument-samples.js` 内嵌采样，无运行时 CDN、联网请求或音频解码器依赖。浏览器通过标准 Base64 解码读取 PCM。
- 录音经截取、重采样、移调与混音；原作者不为本插件背书。
- 参考资料（用于纠正先前过简的琵琶合成思路，未复制其实现）：Ningxin Zhang, “Using a Waveguide to Model the Pipa in Csound”, ICSC 2022，https://csound.com/icsc2022/proceedings/Using%20a%20Waveguide%20to%20Model%20the%20Pipa%20in%20Csound.pdf 。最终琵琶使用 PipaSet 实录，而非声称已经复现该物理模型。
- 数值与浏览器测试不等同于用户听感认可或 Android 真机验收。
