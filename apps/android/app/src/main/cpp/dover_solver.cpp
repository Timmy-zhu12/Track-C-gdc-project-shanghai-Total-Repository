#include <jni.h>
#include <cmath>
#include <vector>

static jfloatArray compute_features(
        JNIEnv* env,
        jintArray jPixels,
        jint width,
        jint height) {
    int size = width * height;
    std::vector<jint> pixels(size);
    env->GetIntArrayRegion(jPixels, 0, size, pixels.data());

    std::vector<float> intensities(size);
    float sumIntensity = 0.f;
    float maxIntensity = 0.f;
    float minIntensity = 255.f;

    for (int i = 0; i < size; ++i) {
        jint pixel = pixels[i];
        float r = static_cast<float>((pixel >> 16) & 0xFF);
        float g = static_cast<float>((pixel >> 8) & 0xFF);
        float b = static_cast<float>(pixel & 0xFF);
        float value = (r + g + b) / 3.0f;
        intensities[i] = value;
        sumIntensity += value;
        maxIntensity = fmax(maxIntensity, value);
        minIntensity = fmin(minIntensity, value);
    }

    float meanIntensity = sumIntensity / size;
    float variance = 0.f;
    for (int i = 0; i < size; ++i) {
        float d = intensities[i] - meanIntensity;
        variance += d * d;
    }
    variance /= size;

    float edgeSum = 0.f;
    int edgeCount = 0;
    for (int y = 1; y < height - 1; ++y) {
        for (int x = 1; x < width - 1; ++x) {
            int idx = y * width + x;
            float center = intensities[idx];
            float gx = intensities[idx + 1] - intensities[idx - 1];
            float gy = intensities[idx + width] - intensities[idx - width];
            edgeSum += std::sqrt(gx * gx + gy * gy);
            edgeCount++;
        }
    }
    float edgeMean = edgeCount > 0 ? edgeSum / edgeCount : 0.f;

    std::vector<float> features(5);
    features[0] = meanIntensity / 255.f;
    features[1] = maxIntensity / 255.f;
    features[2] = minIntensity / 255.f;
    features[3] = variance / (255.f * 255.f);
    features[4] = edgeMean / 255.f;

    jfloatArray output = env->NewFloatArray(5);
    env->SetFloatArrayRegion(output, 0, 5, features.data());
    return output;
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_cardio_gemma_processor_ColorDopplerProcessor_computeDopplerFeatures(
        JNIEnv* env,
        jobject,
        jintArray jPixels,
        jint width,
        jint height) {
    return compute_features(env, jPixels, width, height);
}

extern "C" JNIEXPORT jfloatArray JNICALL
Java_com_cardioconsult_processing_FlowFeatureExtractor_nativeComputeDoverFeatures(
        JNIEnv* env,
        jobject,
        jint width,
        jint height,
        jintArray jPixels) {
    return compute_features(env, jPixels, width, height);
}
