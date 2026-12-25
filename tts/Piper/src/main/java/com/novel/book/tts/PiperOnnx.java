package com.novel.book.tts;

import java.util.Arrays;

/**
 * Piper ONNX voices (Halazy) run in-app through sherpa-onnx, unlike the
 * legacy Piper engine whose encrypted .vmodel files run in the dex runtime.
 * A model package is a zip with config.json, model.onnx, tokens.txt and
 * espeak-ng-data/ at its root.
 */
public final class PiperOnnx {
    public static final VoiceEngineModule ENGINE = new VoiceEngineModule(
            "piper_onnx", "Piper ONNX", "onnx", 22050,
            Arrays.asList(),
            Arrays.asList("model.onnx", "tokens.txt"), false
    );

    private PiperOnnx() {}
}
