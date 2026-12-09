#include <jni.h>

#include <sys/stat.h>

#include <cctype>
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

bool equals_ignore_case(const std::string& left, const std::string& right) {
    if (left.size() != right.size()) {
        return false;
    }
    for (std::size_t index = 0; index < left.size(); ++index) {
        const auto lhs = static_cast<unsigned char>(left[index]);
        const auto rhs = static_cast<unsigned char>(right[index]);
        if (std::tolower(lhs) != std::tolower(rhs)) {
            return false;
        }
    }
    return true;
}
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_suisuisui_nsr_NativeBridge_runtimeVersion(JNIEnv* env, jobject) {
    return to_java(env, "NSR Native Core 0.3.0");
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

extern "C" JNIEXPORT jboolean JNICALL
Java_com_suisuisui_nsr_NativeBridge_validateImportedGame(
    JNIEnv* env, jobject, jstring executable_path) {
    const std::string path = from_java(env, executable_path);
    if (path.empty()) {
        return JNI_FALSE;
    }

    const auto separator = path.find_last_of('/');
    const std::string filename = separator == std::string::npos
        ? path
        : path.substr(separator + 1);
    if (!equals_ignore_case(filename, "NSUNSR.exe")) {
        return JNI_FALSE;
    }

    struct stat metadata {};
    if (stat(path.c_str(), &metadata) != 0 || !S_ISREG(metadata.st_mode)) {
        return JNI_FALSE;
    }
    return JNI_TRUE;
}
