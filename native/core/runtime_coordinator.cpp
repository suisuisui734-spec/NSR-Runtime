#include "core/runtime_coordinator.h"

#include <system_error>

namespace nsr {

RuntimeStatus RuntimeCoordinator::inspect_game(const RuntimeConfig& config) const {
    RuntimeStatus result;

    std::error_code error;
    if (config.game_directory.empty() ||
        !std::filesystem::is_directory(config.game_directory, error) || error) {
        result.state = RuntimeState::GameFolderMissing;
        result.message = "Game directory is missing or inaccessible.";
        return result;
    }

    const auto executable = config.game_directory / config.executable_name;
    error.clear();
    if (!std::filesystem::is_regular_file(executable, error) || error) {
        result.state = RuntimeState::ExecutableMissing;
        result.message = "NSUNSR.exe was not found in the selected game directory.";
        return result;
    }

    result.state = RuntimeState::ReadyForIntegration;
    result.executable_path = executable;
    result.message =
        "Game executable found. CPU translation and Windows compatibility layers "
        "are not integrated yet.";
    return result;
}

const char* to_string(RuntimeState state) noexcept {
    switch (state) {
    case RuntimeState::Idle: return "Idle";
    case RuntimeState::GameFolderMissing: return "GameFolderMissing";
    case RuntimeState::ExecutableMissing: return "ExecutableMissing";
    case RuntimeState::ReadyForIntegration: return "ReadyForIntegration";
    }
    return "Unknown";
}

} // namespace nsr
