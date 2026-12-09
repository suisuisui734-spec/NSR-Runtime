#pragma once

#include <filesystem>
#include <string>

namespace nsr {

enum class RuntimeState {
    Idle,
    GameFolderMissing,
    ExecutableMissing,
    ReadyForIntegration
};

struct RuntimeConfig {
    std::filesystem::path game_directory;
    std::string executable_name = "NSUNSR.exe";
};

struct RuntimeStatus {
    RuntimeState state = RuntimeState::Idle;
    std::filesystem::path executable_path;
    std::string message;
};

class RuntimeCoordinator final {
public:
    RuntimeStatus inspect_game(const RuntimeConfig& config) const;
};

const char* to_string(RuntimeState state) noexcept;

} // namespace nsr
