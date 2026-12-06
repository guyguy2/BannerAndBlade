#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Banner & Blade.
Generates:
- 5 original 16-bit medieval music tracks in app/src/main/assets/music/ (-6.0 dB peak).
- 24 original 16-bit SFX in app/src/main/assets/sfx/ (-0.7 dB peak).
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    return np.arange(int(round(dur_sec * SR)), dtype=np.float64) / SR


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    return np.where(((t * freq) % 1.0) < duty, 1.0, -1.0)


def saw_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * ((t * freq) % 1.0) - 1.0


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def fm_brass(freq: float, dur_sec: float, mod_index: float = 1.6) -> np.ndarray:
    t = t_axis(dur_sec)
    env = np.minimum(1.0, t / 0.025) * np.exp(-1.8 * t)
    mod = mod_index * np.exp(-2.5 * t) * np.sin(2.0 * np.pi * freq * 2.0 * t)
    return np.sin(2.0 * np.pi * freq * t + mod) * env


def lute_pluck(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    env = np.minimum(1.0, t / 0.008) * np.exp(-6.5 * t)
    tone = 0.65 * triangle_wave(freq, dur_sec) + 0.35 * np.sin(2.0 * np.pi * freq * 2.0 * t)
    return lowpass(tone * env, min(3200.0, freq * 5.0))


def snare_hit(dur_sec: float, seed: int) -> np.ndarray:
    t = t_axis(dur_sec)
    n = noise(dur_sec, seed)
    snare = bandpass(n, 900.0, 4600.0) * np.exp(-28.0 * t)
    body = sine_sweep(210.0, 115.0, dur_sec) * np.exp(-32.0 * t) * 0.45
    return snare + body


def noise(dur_sec: float, seed: int) -> np.ndarray:
    rng = np.random.default_rng(seed)
    return rng.uniform(-1.0, 1.0, int(round(dur_sec * SR)))


def fade_edges(x: np.ndarray, fade_ms: float = 4.0) -> np.ndarray:
    n = min(int(round(SR * fade_ms / 1000.0)), len(x) // 4)
    if n <= 0:
        return x
    out = x.copy()
    ramp = np.linspace(0.0, 1.0, n)
    out[:n] *= ramp
    out[-n:] *= ramp[::-1]
    return out


def save_wav(path: str, audio: np.ndarray, peak_amp: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    max_val = float(np.max(np.abs(audio)))
    scaled = audio * (peak_amp / max_val) if max_val > 1e-9 else audio
    pcm = np.clip(scaled * 32767.0, -32768.0, 32767.0).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def midi_to_hz(note: int) -> float:
    return 440.0 * (2.0 ** ((note - 69) / 12.0))


def render_sequence(
    bpm: float,
    total_beats: int,
    melody: list[tuple[float, float, int]],
    bass: list[tuple[float, float, int]],
    drums: list[tuple[float, str]],
    brass_lead: bool = True,
) -> np.ndarray:
    beat_sec = 60.0 / bpm
    total_samples = int(round(total_beats * beat_sec * SR))
    mix = np.zeros(total_samples, dtype=np.float64)

    for start_beat, dur_beats, note in melody:
        idx = int(round(start_beat * beat_sec * SR))
        dur = dur_beats * beat_sec
        hz = midi_to_hz(note)
        seg = fm_brass(hz, dur, 1.8) if brass_lead else lute_pluck(hz, dur)
        end = min(total_samples, idx + len(seg))
        if end > idx:
            mix[idx:end] += seg[: end - idx] * 0.55

    for start_beat, dur_beats, note in bass:
        idx = int(round(start_beat * beat_sec * SR))
        dur = dur_beats * beat_sec
        hz = midi_to_hz(note)
        t = t_axis(dur)
        seg = lowpass(saw_wave(hz, dur) * 0.5 + triangle_wave(hz * 0.5, dur) * 0.5, 650.0)
        seg *= np.minimum(1.0, t / 0.015) * np.exp(-2.2 * t)
        end = min(total_samples, idx + len(seg))
        if end > idx:
            mix[idx:end] += seg[: end - idx] * 0.42

    for k, (start_beat, kind) in enumerate(drums):
        idx = int(round(start_beat * beat_sec * SR))
        if kind == "snare":
            seg = snare_hit(0.16, 100 + k) * 0.45
        else:
            t = t_axis(0.18)
            seg = sine_sweep(130.0, 48.0, 0.18) * np.exp(-16.0 * t) * 0.65
        end = min(total_samples, idx + len(seg))
        if end > idx:
            mix[idx:end] += seg[: end - idx]

    return fade_edges(mix, 8.0)


def generate_music() -> None:
    # 1. Title War March (noble D minor medieval brass & snare)
    melody = [
        (0, 1.0, 62), (1, 0.5, 65), (1.5, 0.5, 69), (2, 1.0, 74), (3, 1.0, 72),
        (4, 1.0, 70), (5, 0.5, 69), (5.5, 0.5, 67), (6, 1.5, 69), (7.5, 0.5, 65),
        (8, 1.0, 62), (9, 0.5, 65), (9.5, 0.5, 69), (10, 1.0, 74), (11, 1.0, 76),
        (12, 1.0, 77), (13, 1.0, 74), (14, 2.0, 72),
    ]
    bass = [(b, 1.0, 38 if (b // 4) % 2 == 0 else 45) for b in range(0, 16, 1)]
    drums = [(b * 0.5, "kick" if b % 2 == 0 else "snare") for b in range(32)]
    save_wav(os.path.join(MUSIC_DIR, "title_war_march.wav"), render_sequence(108, 16, melody, bass, drums, True), BGM_PEAK)

    # 2. Strategic Campaign (tense war-table lute + low drum)
    strat_mel = [
        (0, 1.0, 64), (1, 1.0, 67), (2, 1.0, 71), (3, 1.0, 69),
        (4, 1.0, 67), (5, 1.0, 64), (6, 2.0, 62),
        (8, 1.0, 64), (9, 1.0, 67), (10, 1.0, 72), (11, 1.0, 71),
        (12, 1.0, 69), (13, 1.0, 67), (14, 2.0, 64),
    ]
    strat_bass = [(b, 2.0, 40 if b % 4 == 0 else 43) for b in range(0, 16, 2)]
    strat_drums = [(b, "kick" if b % 2 == 0 else "snare") for b in range(16)]
    save_wav(os.path.join(MUSIC_DIR, "strategic_campaign.wav"), render_sequence(92, 16, strat_mel, strat_bass, strat_drums, False), BGM_PEAK)

    # 3. Tactical Clash (driving 136 BPM combat brass & snare)
    tac_mel = [
        (0, 0.5, 62), (0.5, 0.5, 65), (1, 0.5, 69), (1.5, 0.5, 67),
        (2, 0.5, 70), (2.5, 0.5, 69), (3, 1.0, 74),
        (4, 0.5, 72), (4.5, 0.5, 70), (5, 0.5, 69), (5.5, 0.5, 67),
        (6, 1.0, 65), (7, 1.0, 64),
        (8, 0.5, 62), (8.5, 0.5, 69), (9, 0.5, 74), (9.5, 0.5, 72),
        (10, 1.0, 76), (11, 1.0, 74),
        (12, 0.5, 70), (12.5, 0.5, 69), (13, 0.5, 67), (13.5, 0.5, 65),
        (14, 2.0, 62),
    ]
    tac_bass = [(b * 0.5, 0.5, 38 if (b // 4) % 2 == 0 else 41) for b in range(32)]
    tac_drums = [(b * 0.5, "kick" if b % 2 == 0 else "snare") for b in range(32)]
    save_wav(os.path.join(MUSIC_DIR, "tactical_clash.wav"), render_sequence(136, 16, tac_mel, tac_bass, tac_drums, True), BGM_PEAK)

    # 4. Victory Fanfare
    vic_mel = [
        (0, 0.5, 62), (0.5, 0.5, 66), (1, 0.5, 69), (1.5, 1.0, 74),
        (2.5, 0.5, 73), (3, 1.0, 74), (4, 1.0, 78), (5, 3.0, 81),
    ]
    vic_bass = [(0, 2.0, 38), (2, 2.0, 45), (4, 4.0, 50)]
    vic_drums = [(0, "kick"), (1, "snare"), (2, "kick"), (3, "snare"), (4, "kick"), (4.5, "snare"), (5, "kick")]
    save_wav(os.path.join(MUSIC_DIR, "victory_fanfare.wav"), render_sequence(116, 8, vic_mel, vic_bass, vic_drums, True), BGM_PEAK)

    # 5. Defeat Dirge
    def_mel = [(0, 2.0, 62), (2, 2.0, 60), (4, 2.0, 58), (6, 2.0, 57)]
    def_bass = [(0, 2.0, 38), (2, 2.0, 36), (4, 2.0, 34), (6, 2.0, 33)]
    def_drums = [(0, "kick"), (4, "kick")]
    save_wav(os.path.join(MUSIC_DIR, "defeat_dirge.wav"), render_sequence(74, 8, def_mel, def_bass, def_drums, True), BGM_PEAK)


def generate_sfx() -> None:
    def save_sfx(name: str, data: np.ndarray) -> None:
        save_wav(os.path.join(SFX_DIR, f"{name}.wav"), fade_edges(data, 3.0), SFX_PEAK)

    # Combat & Weapons (8)
    save_sfx("war_horn_zoom", fm_brass(220.0, 0.55, 2.0) + 0.5 * fm_brass(330.0, 0.55, 1.4))
    save_sfx("sword_clash_1", highpass(noise(0.16, 1), 2200.0) * np.exp(-26.0 * t_axis(0.16)) + 0.5 * np.sin(2 * np.pi * 1680.0 * t_axis(0.16)) * np.exp(-22.0 * t_axis(0.16)))
    save_sfx("heavy_armor_hit", sine_sweep(240.0, 65.0, 0.19) * np.exp(-16.0 * t_axis(0.19)) + 0.4 * bandpass(noise(0.19, 2), 400.0, 1400.0) * np.exp(-20.0 * t_axis(0.19)))
    save_sfx("barbarian_cry", bandpass(saw_wave(195.0, 0.28), 300.0, 1900.0) * np.exp(-8.5 * t_axis(0.28)) + 0.35 * sine_sweep(310.0, 170.0, 0.28) * np.exp(-7.0 * t_axis(0.28)))
    save_sfx("bow_twang_release", sine_sweep(420.0, 165.0, 0.14) * np.exp(-22.0 * t_axis(0.14)) + 0.3 * highpass(noise(0.14, 3), 2600.0) * np.exp(-35.0 * t_axis(0.14)))
    save_sfx("arrow_volley_hit", bandpass(noise(0.12, 4), 1200.0, 4200.0) * np.exp(-32.0 * t_axis(0.12)) + 0.4 * sine_sweep(580.0, 190.0, 0.12) * np.exp(-28.0 * t_axis(0.12)))
    save_sfx("shield_block", sine_sweep(340.0, 120.0, 0.15) * np.exp(-20.0 * t_axis(0.15)) + 0.45 * bandpass(noise(0.15, 5), 1600.0, 3800.0) * np.exp(-24.0 * t_axis(0.15)))
    save_sfx("friendly_fire_ping", (pulse_wave(740.0, 0.18, 0.25) * 0.5 + pulse_wave(520.0, 0.18, 0.25) * 0.5) * np.exp(-14.0 * t_axis(0.18)))

    # Strategic & Logistics (8)
    save_sfx("march_cadence", snare_hit(0.12, 6) * 0.7 + sine_sweep(120.0, 55.0, 0.12) * np.exp(-22.0 * t_axis(0.12)))
    save_sfx("river_splash", bandpass(noise(0.24, 7), 400.0, 2600.0) * np.exp(-11.0 * t_axis(0.24)))
    save_sfx("village_supply_chime", lute_pluck(587.3, 0.26) + np.roll(lute_pluck(880.0, 0.26), int(0.06 * SR)))
    save_sfx("fort_recruit_trumpet", fm_brass(440.0, 0.36, 1.5) + 0.5 * fm_brass(659.2, 0.36, 1.2))
    save_sfx("spy_stealth_shimmer", bandpass(noise(0.22, 8), 2400.0, 6000.0) * np.exp(-12.0 * t_axis(0.22)) + 0.4 * sine_sweep(980.0, 1480.0, 0.22) * np.exp(-14.0 * t_axis(0.22)))
    save_sfx("spy_captured_sting", (saw_wave(311.1, 0.32) + 0.6 * saw_wave(220.0, 0.32)) * np.exp(-9.0 * t_axis(0.32)))
    save_sfx("banner_captured", fm_brass(523.25, 0.38, 1.6) + 0.6 * fm_brass(783.99, 0.38, 1.3))
    save_sfx("retreat_horn", sine_sweep(392.0, 246.9, 0.42) * np.exp(-5.0 * t_axis(0.42)) + 0.35 * saw_wave(246.9, 0.42) * np.exp(-7.0 * t_axis(0.42)))

    # UI & Alerts (8)
    save_sfx("encounter_drum", snare_hit(0.22, 9) + sine_sweep(145.0, 52.0, 0.22) * np.exp(-15.0 * t_axis(0.22)))
    save_sfx("formation_snap", sine_sweep(680.0, 1020.0, 0.10) * np.exp(-32.0 * t_axis(0.10)))
    save_sfx("split_join_clink", (np.sin(2 * np.pi * 1320.0 * t_axis(0.13)) + 0.6 * np.sin(2 * np.pi * 1980.0 * t_axis(0.13))) * np.exp(-26.0 * t_axis(0.13)))
    save_sfx("pause_toggle", triangle_wave(520.0, 0.09) * np.exp(-34.0 * t_axis(0.09)))
    save_sfx("ui_parchment_tap", bandpass(noise(0.07, 10), 1100.0, 3200.0) * np.exp(-42.0 * t_axis(0.07)) + 0.4 * triangle_wave(780.0, 0.07) * np.exp(-40.0 * t_axis(0.07)))
    save_sfx("surrender_bell", (np.sin(2 * np.pi * 587.3 * t_axis(0.55)) + 0.5 * np.sin(2 * np.pi * 1174.6 * t_axis(0.55))) * np.exp(-4.5 * t_axis(0.55)))
    save_sfx("victory_cheer", fm_brass(587.3, 0.45, 1.5) + 0.5 * fm_brass(880.0, 0.45, 1.5))
    save_sfx("defeat_gong", lowpass(noise(0.65, 11), 620.0) * np.exp(-3.8 * t_axis(0.65)) + sine_sweep(130.0, 62.0, 0.65) * np.exp(-3.2 * t_axis(0.65)))


def main() -> None:
    generate_music()
    generate_sfx()
    print(f"Generated 5 music tracks in {MUSIC_DIR} and 24 SFX in {SFX_DIR}")


if __name__ == "__main__":
    main()
