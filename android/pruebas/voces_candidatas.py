#!/usr/bin/env python3
"""Compara voces gratuitas en español: rapidez (cuántas veces más rápido que en tiempo real), tono (mujer/hombre)
y deja muestras en mp3 para escucharlas. Uso: voces_candidatas.py CARPETA_MODELOS SALIDA"""
import os, sys, time, json, wave, subprocess, traceback
import numpy as np, sherpa_onnx as so
M, OUT = sys.argv[1:3]; os.makedirs(OUT, exist_ok=True)
TEXTO = ("Buenas tardes, esto es Radio de ruta. Acabamos de escuchar una canción preciosa de Natalia Lafourcade, "
         "y ahora seguimos en el camino con algo de rock en español. Son las cuatro y veinte, el cielo está despejado "
         "y la temperatura es de veintiocho grados.")
informe = []
def log(s): print(s, flush=True); informe.append(s)
def guardar(nombre, x, sr):
    w = os.path.join(OUT, nombre + ".wav")
    with wave.open(w, "w") as f: f.setnchannels(1); f.setsampwidth(2); f.setframerate(sr); f.writeframes((np.clip(x, -1, 1) * 32767).astype(np.int16).tobytes())
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", w, "-b:a", "64k", os.path.join(OUT, nombre + ".mp3")]); os.remove(w)
def tono(x, sr):
    """Tono medio de la voz (Hz) por autocorrelación en tramos con voz."""
    f0 = []; n = int(sr * .04)
    for i in range(0, len(x) - n, n):
        s = x[i:i + n]
        if np.sqrt((s ** 2).mean()) < .02: continue
        c = np.correlate(s, s, "full")[n - 1:]; lo, hi = int(sr / 400), int(sr / 70)
        k = lo + int(np.argmax(c[lo:hi]))
        if c[k] > .3 * c[0]: f0.append(sr / k)
    return float(np.median(f0)) if f0 else 0.0
def medir(nombre, generar, sr_fn):
    try:
        generar("Hola.")   # calentar
        t0 = time.time(); x = np.array(generar(TEXTO), dtype=np.float32); dt = time.time() - t0
        sr = sr_fn(); dur = len(x) / sr; f0 = tono(x, sr)
        log(f"{nombre}: {dur:.1f} s de voz en {dt:.2f} s → {dur/dt:.1f}× más rápido que en vivo · tono {f0:.0f} Hz ({'mujer' if f0 > 160 else 'hombre'}) · {sr} Hz")
        guardar(nombre, x, sr)
        return {"rapidez": dur / dt, "tono": f0}
    except Exception as e:
        log(f"{nombre}: FALLÓ {e}"); traceback.print_exc()

def hilos(): return 2
res = {}
# Piper (VITS)
for d in sorted(os.listdir(M)):
    p = os.path.join(M, d)
    if not d.startswith("vits-piper") or not os.path.isdir(p): continue
    onnx = [f for f in os.listdir(p) if f.endswith(".onnx")][0]
    mb = sum(os.path.getsize(os.path.join(r, f)) for r, _, fs in os.walk(p) for f in fs) / 1e6
    cfg = so.OfflineTtsConfig(model=so.OfflineTtsModelConfig(vits=so.OfflineTtsVitsModelConfig(model=os.path.join(p, onnx), tokens=os.path.join(p, "tokens.txt"), data_dir=os.path.join(p, "espeak-ng-data")), num_threads=hilos()))
    t = so.OfflineTts(cfg)
    log(f"--- {d} ({mb:.0f} MB, {t.num_speakers} voces)")
    for sid in range(min(t.num_speakers, 2)):
        res[f"{d}-{sid}"] = medir(f"{d.replace('vits-piper-', '')}-voz{sid}", lambda s, sid=sid: t.generate(s, sid=sid, speed=1.0).samples, lambda: t.sample_rate)
# Supertonic
st = [d for d in os.listdir(M) if "supertonic" in d]
for d in st:
    p = os.path.join(M, d)
    log(f"--- {d}: archivos " + ", ".join(f"{f} ({os.path.getsize(os.path.join(p, f))/1e6:.1f} MB)" for f in sorted(os.listdir(p))))
    log("clases: " + ", ".join(n for n in dir(so) if "Supertonic" in n or "Generation" in n))
    try:
        sc = so.OfflineTtsSupertonicModelConfig(
            duration_predictor=os.path.join(p, "duration_predictor.int8.onnx"), text_encoder=os.path.join(p, "text_encoder.int8.onnx"),
            vector_estimator=os.path.join(p, "vector_estimator.int8.onnx"), vocoder=os.path.join(p, "vocoder.int8.onnx"),
            tts_json=os.path.join(p, "tts.json"), unicode_indexer=os.path.join(p, "unicode_indexer.bin"), voice_style=os.path.join(p, "voice.bin"))
        t = so.OfflineTts(so.OfflineTtsConfig(model=so.OfflineTtsModelConfig(supertonic=sc, num_threads=hilos())))
        log(f"supertonic: {t.num_speakers} voces · {t.sample_rate} Hz")
        try: log("GenerationConfig: " + str([a for a in dir(so.GenerationConfig) if not a.startswith('_')]))
        except Exception: pass
        for pasos in (8, 5):
            for sid in range(t.num_speakers):
                def gen(s, sid=sid, pasos=pasos):
                    gc = so.GenerationConfig(); gc.sid = sid; gc.num_steps = pasos; gc.speed = 1.0; gc.extra = {"lang": "es"}
                    return t.generate(s, gc).samples
                if pasos == 8 or sid in (0, 5):
                    res[f"supertonic-{sid}-p{pasos}"] = medir(f"supertonic-voz{sid}-pasos{pasos}", gen, lambda: t.sample_rate)
    except Exception as e:
        log(f"supertonic FALLÓ: {e}"); traceback.print_exc()
open(os.path.join(OUT, "leeme.txt"), "w").write("VOCES CANDIDATAS (en la computadora de GitHub, 2 hilos)\n\n" + "\n".join(informe) + "\n")
