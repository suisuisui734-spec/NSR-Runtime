#include <jni.h>

#include <string>

namespace {
std::string from_java(JNIEnv* env, jstring value) {
    if (value == nullptr) {
        return {};
    }
    const char* chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) {
        return {};
    }
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

jstring to_java(JNIEnv* env, const std::string& value) {
    return env->NewStringUTF(value.c_str());
}
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_suisuisui_nsr_NativeBridge_runtimeVersion(JNIEnv* env, jobject) {
    return to_java(env, "NSR Native Core 0.2.0");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_suisuisui_nsr_NativeBridge_reportGameSelection(
    JNIEnv* env, jobject, jstring tree_uri, jboolean executable_found) {
    const std::string uri = from_java(env, tree_uri);
    if (uri.empty()) {
        return to_java(env, "Folder selection is invalid.");
    }
    if (executable_found == JNI_FALSE) {
        return to_java(env,
            "Folder permission granted, but NSUNSR.exe was not found in the selected folder. "
            "Choose the exact game directory.");
    }
    return to_java(env,
        "NSUNSR.exe detected. Folder access is granted.\n"
        "Status: ready for compatibility-layer integration.\n"
        "Box64 and Wine are not integrated yet; the game cannot be launched in this build.");
}
