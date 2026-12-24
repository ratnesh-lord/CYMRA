#include <jni.h>
#include "DspEngine.h"
#include <memory>

using namespace fable::dsp;

namespace {
DspEngine* fromHandle(jlong handle) {
    return reinterpret_cast<DspEngine*>(handle);
}
} // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeCreate(
    JNIEnv*, jobject, jfloat sampleRate, jint channels
) {
    auto* engine = new DspEngine();
    engine->prepare(sampleRate, channels);
    return reinterpret_cast<jlong>(engine);
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeDestroy(
    JNIEnv*, jobject, jlong handle
) {
    delete fromHandle(handle);
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativePrepare(
    JNIEnv*, jobject, jlong handle, jfloat sampleRate, jint channels
) {
    if (auto* engine = fromHandle(handle)) {
        engine->prepare(sampleRate, channels);
    }
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeReset(
    JNIEnv*, jobject, jlong handle
) {
    if (auto* engine = fromHandle(handle)) {
        engine->reset();
    }
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeProcessFloat(
    JNIEnv* env, jobject, jlong handle, jfloatArray buffer, jint numFrames, jint numChannels
) {
    auto* engine = fromHandle(handle);
    if (!engine || !buffer) return;
    jfloat* data = env->GetFloatArrayElements(buffer, nullptr);
    if (data) {
        engine->processInterleaved(data, numFrames, numChannels);
        env->ReleaseFloatArrayElements(buffer, data, 0);
    }
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeUpdateConfig(
    JNIEnv* env, jobject, jlong handle,
    jboolean bypass,
    jfloat intensity,
    jfloat preampDb,
    jfloat outputGainDb,
    jfloat transitionMs,
    jboolean eqEnabled,
    jfloatArray eqFreqs,
    jfloatArray eqGains,
    jfloatArray eqQs,
    jintArray eqTypes,
    jboolean lowPassEnabled,
    jfloat lowPassHz,
    jboolean highPassEnabled,
    jfloat highPassHz,
    jboolean notchEnabled,
    jfloat notchHz,
    jboolean satEnabled,
    jint satMode,
    jfloat satDrive,
    jfloat satWarmth,
    jfloat satMix,
    jboolean stereoEnabled,
    jfloat stereoWidth,
    jboolean monoCompatBass,
    jboolean reverbEnabled,
    jint reverbMode,
    jfloat reverbSize,
    jfloat reverbDamping,
    jfloat reverbMix,
    jboolean compEnabled,
    jfloat compThresholdDb,
    jfloat compRatio,
    jfloat compAttackMs,
    jfloat compReleaseMs,
    jfloat compMakeupDb,
    jboolean vinylEnabled,
    jfloat vinylNoise,
    jfloat vinylCrackle,
    jboolean limiterEnabled,
    jfloat limiterCeilingDb,
    jboolean immediate
) {
    auto* engine = fromHandle(handle);
    if (!engine) return;

    DspConfig cfg{};
    cfg.bypass = bypass;
    cfg.intensity = intensity;
    cfg.preampDb = preampDb;
    cfg.outputGainDb = outputGainDb;
    cfg.transitionMs = transitionMs;
    cfg.eqEnabled = eqEnabled;

    const jsize bandCount = std::min<jsize>(kMaxEqBands, env->GetArrayLength(eqFreqs));
    jfloat freqs[kMaxEqBands]{};
    jfloat gains[kMaxEqBands]{};
    jfloat qs[kMaxEqBands]{};
    jint types[kMaxEqBands]{};
    env->GetFloatArrayRegion(eqFreqs, 0, bandCount, freqs);
    env->GetFloatArrayRegion(eqGains, 0, bandCount, gains);
    env->GetFloatArrayRegion(eqQs, 0, bandCount, qs);
    env->GetIntArrayRegion(eqTypes, 0, bandCount, types);

    for (int i = 0; i < bandCount; ++i) {
        cfg.eqBands[i].frequencyHz = freqs[i];
        cfg.eqBands[i].gainDb = gains[i];
        cfg.eqBands[i].q = qs[i];
        cfg.eqBands[i].type = static_cast<FilterType>(types[i]);
        cfg.eqBands[i].enabled = true;
    }

    cfg.filters.lowPassEnabled = lowPassEnabled;
    cfg.filters.lowPassHz = lowPassHz;
    cfg.filters.highPassEnabled = highPassEnabled;
    cfg.filters.highPassHz = highPassHz;
    cfg.filters.notchEnabled = notchEnabled;
    cfg.filters.notchHz = notchHz;

    cfg.saturation.enabled = satEnabled;
    cfg.saturation.mode = static_cast<SaturationMode>(satMode);
    cfg.saturation.drive = satDrive;
    cfg.saturation.warmth = satWarmth;
    cfg.saturation.mix = satMix;

    cfg.stereo.enabled = stereoEnabled;
    cfg.stereo.width = stereoWidth;
    cfg.stereo.monoCompatBass = monoCompatBass;

    cfg.reverb.enabled = reverbEnabled;
    cfg.reverb.mode = static_cast<ReverbMode>(reverbMode);
    cfg.reverb.size = reverbSize;
    cfg.reverb.damping = reverbDamping;
    cfg.reverb.mix = reverbMix;

    cfg.compressor.enabled = compEnabled;
    cfg.compressor.thresholdDb = compThresholdDb;
    cfg.compressor.ratio = compRatio;
    cfg.compressor.attackMs = compAttackMs;
    cfg.compressor.releaseMs = compReleaseMs;
    cfg.compressor.makeupGainDb = compMakeupDb;

    cfg.vinyl.enabled = vinylEnabled;
    cfg.vinyl.noiseLevel = vinylNoise;
    cfg.vinyl.crackleAmount = vinylCrackle;

    cfg.limiter.enabled = limiterEnabled;
    cfg.limiter.ceilingDb = limiterCeilingDb;

    engine->setConfig(cfg, immediate);
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeGetMetering(
    JNIEnv* env, jobject, jlong handle, jfloatArray outMetrics
) {
    auto* engine = fromHandle(handle);
    if (!engine || !outMetrics || env->GetArrayLength(outMetrics) < 6) return;
    const MeteringSnapshot snap = engine->getMetering();
    jfloat vals[6] = {
        snap.inputPeakDb,
        snap.outputPeakDb,
        snap.outputRmsDb,
        snap.gainReductionDb,
        snap.stereoCorrelation,
        snap.limiterActive ? 1.0f : 0.0f
    };
    env->SetFloatArrayRegion(outMetrics, 0, 6, vals);
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeGetSpectrum(
    JNIEnv* env, jobject, jlong handle, jfloatArray outBins
) {
    auto* engine = fromHandle(handle);
    if (!engine || !outBins) return;
    const jsize len = env->GetArrayLength(outBins);
    float bins[FftAnalyzer::kNumBins]{};
    engine->computeSpectrum(bins, std::min<int>(len, FftAnalyzer::kNumBins));
    env->SetFloatArrayRegion(outBins, 0, std::min<jsize>(len, FftAnalyzer::kNumBins), bins);
}

JNIEXPORT void JNICALL
Java_com_fable_audio_audio_dsp_NativeDspBridge_nativeGetWaveform(
    JNIEnv* env, jobject, jlong handle, jfloatArray outSamples
) {
    auto* engine = fromHandle(handle);
    if (!engine || !outSamples) return;
    const jsize len = env->GetArrayLength(outSamples);
    std::vector<float> tmp(len, 0.0f);
    engine->copyAnalysisSamples(tmp.data(), len);
    env->SetFloatArrayRegion(outSamples, 0, len, tmp.data());
}

} // extern "C"
