#include <jni.h>

#include <sys/stat.h>

#include <cctype>
#include <sstream>
#include <string>

#ifdef NSR_HAS_VULKAN
#include <vulkan/vulkan.h>
#endif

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

#ifdef NSR_HAS_VULKAN
const char* gpu_vendor(std::uint32_t vendor_id) {
    switch (vendor_id) {
        case 0x13B5: return "ARM (Mali family)";
        case 0x5143: return "Qualcomm (Adreno family)";
        case 0x1010: return "Imagination (PowerVR family)";
        case 0x10DE: return "NVIDIA";
        case 0x1002: return "AMD";
        case 0x8086: return "Intel";
        default: return "Unknown vendor";
    }
}

std::string query_vulkan_devices() {
    VkApplicationInfo app_info{};
    app_info.sType = VK_STRUCTURE_TYPE_APPLICATION_INFO;
    app_info.pApplicationName = "NSR Runtime";
    app_info.applicationVersion = 1;
    app_info.pEngineName = "NSR capability probe";
    app_info.engineVersion = 1;
    app_info.apiVersion = VK_API_VERSION_1_0;

    VkInstanceCreateInfo create_info{};
    create_info.sType = VK_STRUCTURE_TYPE_INSTANCE_CREATE_INFO;
    create_info.pApplicationInfo = &app_info;

    VkInstance instance = VK_NULL_HANDLE;
    const VkResult create_result = vkCreateInstance(&create_info, nullptr, &instance);
    if (create_result != VK_SUCCESS) {
        std::ostringstream out;
        out << "Vulkan loader present, instance creation failed (VkResult "
            << static_cast<int>(create_result) << ").";
        return out.str();
    }

    std::uint32_t count = 0;
    VkResult result = vkEnumeratePhysicalDevices(instance, &count, nullptr);
    if (result != VK_SUCCESS || count == 0) {
        vkDestroyInstance(instance, nullptr);
        return "Vulkan instance available, but no physical device was enumerated.";
    }

    std::string report;
    std::uint32_t available = count;
    result = vkEnumeratePhysicalDevices(instance, &available, nullptr);
    if (result == VK_SUCCESS && available > 0) {
        VkPhysicalDeviceProperties properties{};
        std::uint32_t one = 1;
        VkPhysicalDevice device = VK_NULL_HANDLE;
        if (vkEnumeratePhysicalDevices(instance, &one, &device) == VK_SUCCESS) {
            vkGetPhysicalDeviceProperties(device, &properties);
            std::ostringstream out;
            out << "Vulkan: available\n"
                << "GPU: " << properties.deviceName << "\n"
                << "Vendor: " << gpu_vendor(properties.vendorID) << "\n"
                << "Vulkan API: "
                << VK_VERSION_MAJOR(properties.apiVersion) << "."
                << VK_VERSION_MINOR(properties.apiVersion) << "."
                << VK_VERSION_PATCH(properties.apiVersion);
            report = out.str();
        }
    }
    vkDestroyInstance(instance, nullptr);
    return report.empty() ? "Vulkan device query failed." : report;
}
#endif
} // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_suisuisui_nsr_NativeBridge_runtimeVersion(JNIEnv* env, jobject) {
    return to_java(env, "NSR Native Core 0.4.0");
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_suisuisui_nsr_NativeBridge_graphicsProfile(JNIEnv* env, jobject) {
#ifdef NSR_HAS_VULKAN
    return to_java(env, query_vulkan_devices());
#else
    return to_java(env, "Vulkan loader not linked; graphics backend is not yet detected.");
#endif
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
