import { SongComposition } from "../types/studio";

export interface SynthesizedWebTrack {
  audioUrl: string;
  blob: Blob;
  waveform: number[];
  durationSec: number;
}

interface ParsedChord {
  rootMidi: number;
  isMinor: boolean;
}

const SAMPLE_RATE = 22050;

function midiToFreq(midi: number): number {
  return 440.0 * Math.pow(2.0, (midi - 69) / 12.0);
}

function parseSingleChord(symbol: string): ParsedChord | null {
  const clean = symbol.trim();
  if (!clean) return null;
  const letter = clean[0].toUpperCase();
  const baseOffsets: Record<string, number> = {
    C: 0,
    D: 2,
    E: 4,
    F: 5,
    G: 7,
    A: 9,
    B: 11,
  };
  if (!(letter in baseOffsets)) return null;
  let accidental = 0;
  if (clean.length > 1 && clean[1] === "#") accidental = 1;
  else if (clean.length > 1 && clean[1] === "b") accidental = -1;
  const isMinor = /m/i.test(clean) && !/maj/i.test(clean);
  return {
    rootMidi: 48 + baseOffsets[letter] + accidental,
    isMinor,
  };
}

function parseChords(progression: string[] | undefined, fallbackKey: string): ParsedChord[] {
  const parsed = (progression || [])
    .map(parseSingleChord)
    .filter((c): c is ParsedChord => c !== null);
  if (parsed.length > 0) return parsed;
  const root = parseSingleChord(fallbackKey) || { rootMidi: 45, isMinor: true };
  return root.isMinor
    ? [
        root,
        { rootMidi: root.rootMidi - 4, isMinor: false },
        { rootMidi: root.rootMidi + 3, isMinor: false },
        { rootMidi: root.rootMidi - 2, isMinor: false },
      ]
    : [
        root,
        { rootMidi: root.rootMidi + 7, isMinor: false },
        { rootMidi: root.rootMidi + 9, isMinor: true },
        { rootMidi: root.rootMidi + 5, isMinor: false },
      ];
}

function addChordPad(
  mix: Float32Array,
  startSample: number,
  lengthSamples: number,
  rootMidi: number,
  isMinor: boolean,
  gain: number,
  warm: boolean
) {
  const f1 = midiToFreq(rootMidi);
  const f2 = midiToFreq(rootMidi + (isMinor ? 3 : 4));
  const f3 = midiToFreq(rootMidi + 7);
  const end = Math.min(startSample + lengthSamples, mix.length);
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    const prog = (i - startSample) / lengthSamples;
    const env = Math.max(0, Math.sin(Math.PI * prog));
    const v =
      Math.sin(2 * Math.PI * f1 * t) +
      0.75 * Math.sin(2 * Math.PI * f2 * t) +
      0.75 * Math.sin(2 * Math.PI * f3 * t) +
      (warm ? 0.2 * Math.sin(4 * Math.PI * f1 * t) : 0);
    mix[i] += (v / 2.7) * env * gain;
  }
}

function addKick(
  mix: Float32Array,
  startSample: number,
  durationSec: number,
  startHz: number,
  endHz: number,
  gain: number
) {
  const len = Math.floor(durationSec * SAMPLE_RATE);
  const end = Math.min(startSample + len, mix.length);
  let phase = 0;
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    const freq = endHz + (startHz - endHz) * Math.exp(-t * 28.0);
    phase += (2 * Math.PI * freq) / SAMPLE_RATE;
    const env = Math.exp(-t / (durationSec * 0.4));
    mix[i] += Math.sin(phase) * env * gain;
  }
}

function addSnareOrRim(mix: Float32Array, startSample: number, isRim: boolean, gain: number) {
  const len = Math.floor((isRim ? 0.08 : 0.16) * SAMPLE_RATE);
  const end = Math.min(startSample + len, mix.length);
  let seed = (startSample * 1664525 + 1013904223) | 0;
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    seed = (seed * 1664525 + 1013904223) | 0;
    const noise = ((seed >>> 16) & 0xffff) / 32768.0 - 1.0;
    const tone = Math.sin(2 * Math.PI * (isRim ? 760.0 : 195.0) * t);
    const env = Math.exp(-t * (isRim ? 45.0 : 22.0));
    const sample = isRim ? 0.65 * tone + 0.35 * noise : 0.7 * noise + 0.3 * tone;
    mix[i] += sample * env * gain;
  }
}

function addKalanguDrum(
  mix: Float32Array,
  startSample: number,
  baseFreq: number,
  glideUp: boolean,
  gain: number
) {
  const len = Math.floor(0.22 * SAMPLE_RATE);
  const end = Math.min(startSample + len, mix.length);
  let phase = 0;
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    const freq = glideUp
      ? baseFreq * (0.9 + 0.45 * (1.0 - Math.exp(-t * 14.0)))
      : baseFreq * (1.3 - 0.35 * (1.0 - Math.exp(-t * 12.0)));
    phase += (2 * Math.PI * freq) / SAMPLE_RATE;
    const env = Math.exp(-t * 11.0);
    mix[i] += (Math.sin(phase) + 0.3 * Math.sin(2 * phase)) * env * gain;
  }
}

function addHiHat(mix: Float32Array, startSample: number, open: boolean, gain: number) {
  const len = Math.floor((open ? 0.14 : 0.045) * SAMPLE_RATE);
  const end = Math.min(startSample + len, mix.length);
  let seed = (startSample * 1103515245 + 12345) | 0;
  let prev = 0;
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    seed = (seed * 1103515245 + 12345) | 0;
    const raw = ((seed >>> 16) & 0xffff) / 32768.0 - 1.0;
    const hp = raw - prev;
    prev = raw;
    const env = Math.exp(-t * (open ? 18.0 : 65.0));
    mix[i] += hp * 0.5 * env * gain;
  }
}

function addBassNote(
  mix: Float32Array,
  startSample: number,
  durationSec: number,
  freq: number,
  gain: number
) {
  const len = Math.floor(durationSec * SAMPLE_RATE);
  const end = Math.min(startSample + len, mix.length);
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    const env = Math.exp(-t * 5.2);
    const v = 0.78 * Math.sin(2 * Math.PI * freq * t) + 0.22 * Math.sin(4 * Math.PI * freq * t);
    mix[i] += v * env * gain;
  }
}

function addLeadPluck(
  mix: Float32Array,
  startSample: number,
  durationSec: number,
  freq: number,
  gain: number,
  brassLike: boolean
) {
  const len = Math.floor(durationSec * SAMPLE_RATE);
  const end = Math.min(startSample + len, mix.length);
  for (let i = startSample; i < end; i++) {
    const t = (i - startSample) / SAMPLE_RATE;
    const attack = Math.min(1.0, t / 0.015);
    const env = attack * Math.exp(-t * (brassLike ? 4.0 : 6.5));
    const v = brassLike
      ? 0.65 * Math.sin(2 * Math.PI * freq * t) +
        0.3 * Math.sin(4 * Math.PI * freq * t) +
        0.15 * Math.sin(6 * Math.PI * freq * t)
      : 0.75 * Math.sin(2 * Math.PI * freq * t) + 0.25 * Math.sin(4 * Math.PI * freq * t);
    mix[i] += v * env * gain;
  }
}

function encodeWavBlob(mix: Float32Array): Blob {
  const buffer = new ArrayBuffer(44 + mix.length * 2);
  const view = new DataView(buffer);

  const writeAscii = (offset: number, str: string) => {
    for (let i = 0; i < str.length; i++) {
      view.setUint8(offset + i, str.charCodeAt(i));
    }
  };

  writeAscii(0, "RIFF");
  view.setUint32(4, 36 + mix.length * 2, true);
  writeAscii(8, "WAVE");
  writeAscii(12, "fmt ");
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true); // PCM
  view.setUint16(22, 1, true); // Mono
  view.setUint32(24, SAMPLE_RATE, true);
  view.setUint32(28, SAMPLE_RATE * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  writeAscii(36, "data");
  view.setUint32(40, mix.length * 2, true);

  const fadeSamples = Math.floor(SAMPLE_RATE * 0.4);
  for (let i = 0; i < mix.length; i++) {
    let env = 1.0;
    if (i < 440) env = i / 440;
    if (i > mix.length - fadeSamples) {
      env = Math.max(0, mix.length - i) / fadeSamples;
    }
    const limited = Math.tanh(mix[i] * env * 1.15);
    const s16 = Math.max(-32768, Math.min(32767, Math.floor(limited * 32767)));
    view.setInt16(44 + i * 2, s16, true);
  }

  return new Blob([buffer], { type: "audio/wav" });
}

export function synthesizeWebTrack(
  song: SongComposition,
  variationSeed = 1
): SynthesizedWebTrack {
  const bpm = Math.min(150, Math.max(72, (song.bpm || 104) + (variationSeed === 2 ? 3 : 0)));
  const stepDurationSec = 60.0 / bpm / 4.0;
  const totalBars = 16;
  const totalSteps = totalBars * 16;
  const totalDurationSec = totalSteps * stepDurationSec;
  const totalSamples = Math.max(SAMPLE_RATE * 10, Math.floor(totalDurationSec * SAMPLE_RATE));
  const mix = new Float32Array(totalSamples);

  const chords = parseChords(song.chordProgression, song.musicalKey);
  const genreLower = `${song.genre} ${song.styleTags || ""}`.toLowerCase();
  const isHausaTrad =
    genreLower.includes("hausa") ||
    genreLower.includes("kalangu") ||
    genreLower.includes("traditional");
  const isHipHop =
    genreLower.includes("hip-hop") ||
    genreLower.includes("trap") ||
    genreLower.includes("drill") ||
    genreLower.includes("rap") ||
    genreLower.includes("808");
  const isAmapiano = genreLower.includes("amapiano");
  const isGospelOrRnB =
    genreLower.includes("gospel") ||
    genreLower.includes("r&b") ||
    genreLower.includes("soul");

  const isMinorKey = /minor/i.test(song.musicalKey) || chords[0]?.isMinor === true;
  const melodyScale = isMinorKey ? [0, 3, 5, 7, 10, 12, 15] : [0, 2, 4, 7, 9, 12, 14];
  const melodyPattern =
    variationSeed === 1
      ? [0, -1, 2, 3, 4, -1, 3, 2, 0, -1, 4, 5, 4, 3, 2, -1]
      : [4, -1, 5, 4, 2, 3, -1, 0, 2, 4, -1, 6, 5, 4, 2, -1];

  for (let bar = 0; bar < totalBars; bar++) {
    const chord = chords[bar % chords.length];
    const barStartSample = Math.floor(bar * 16 * stepDurationSec * SAMPLE_RATE);
    const barLengthSamples = Math.floor(16 * stepDurationSec * SAMPLE_RATE);
    const energy = bar < 2 ? 0.55 : bar >= 6 && bar <= 11 ? 1.0 : bar >= 14 ? 0.72 : 0.85;

    addChordPad(
      mix,
      barStartSample,
      barLengthSamples,
      chord.rootMidi + 12,
      chord.isMinor,
      0.16 * energy,
      !isHipHop
    );

    for (let step = 0; step < 16; step++) {
      const stepStart = Math.floor((bar * 16 + step) * stepDurationSec * SAMPLE_RATE);
      if (stepStart >= totalSamples) break;

      const hitKick = isHipHop
        ? step === 0 || step === 6 || step === 10 || (variationSeed === 2 && step === 13)
        : isAmapiano
          ? step === 0 || step === 4 || step === 8 || step === 12
          : step === 0 || step === 3 || step === 6 || step === 8 || step === 14;
      if (hitKick) {
        addKick(
          mix,
          stepStart,
          isHipHop ? 0.34 : 0.2,
          isHipHop ? 128 : 118,
          44,
          0.42 * energy
        );
      }

      const hitSnare =
        isHipHop || isGospelOrRnB
          ? step === 4 || step === 12
          : step === 4 || step === 10 || step === 12;
      if (hitSnare && bar >= 1) {
        addSnareOrRim(mix, stepStart, !isHipHop && step === 10, 0.24 * energy);
      }

      if (isHausaTrad && (step === 2 || step === 5 || step === 9 || step === 14)) {
        addKalanguDrum(
          mix,
          stepStart,
          midiToFreq(chord.rootMidi + 7),
          step === 2 || step === 9,
          0.25 * energy
        );
      }

      if (step % 2 === 0 || (isHipHop && (step === 7 || step === 11 || step === 15))) {
        addHiHat(mix, stepStart, step === 14, step % 4 === 2 ? 0.11 : 0.06);
      }

      const hitBass = isAmapiano
        ? step === 0 || step === 3 || step === 7 || step === 10 || step === 14
        : step === 0 || step === 6 || step === 8 || step === 12;
      if (hitBass) {
        const bassMidi = chord.rootMidi - 12 + (step === 12 ? 7 : 0);
        addBassNote(
          mix,
          stepStart,
          stepDurationSec * 2.2,
          midiToFreq(bassMidi),
          (isAmapiano ? 0.34 : 0.26) * energy
        );
      }

      if (bar >= 2) {
        const deg = melodyPattern[step];
        if (deg >= 0) {
          const offset = melodyScale[deg % melodyScale.length];
          const leadMidi = chord.rootMidi + 24 + offset;
          addLeadPluck(
            mix,
            stepStart,
            stepDurationSec * 1.9,
            midiToFreq(leadMidi),
            bar >= 6 && bar <= 11 ? 0.21 : 0.14,
            isHausaTrad
          );
        }
      }
    }
  }

  const blob = encodeWavBlob(mix);
  const audioUrl = URL.createObjectURL(blob);

  const barsCount = 48;
  const chunk = Math.max(1, Math.floor(totalSamples / barsCount));
  const waveform: number[] = [];
  for (let b = 0; b < barsCount; b++) {
    const start = b * chunk;
    const end = Math.min(totalSamples, (b + 1) * chunk);
    let peak = 0;
    for (let i = start; i < end; i += 8) {
      const a = Math.abs(mix[i]);
      if (a > peak) peak = a;
    }
    waveform.push(Math.min(1, Math.max(0.15, peak)));
  }

  return {
    audioUrl,
    blob,
    waveform,
    durationSec: Math.round(totalDurationSec),
  };
}
