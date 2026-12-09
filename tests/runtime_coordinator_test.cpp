#include "core/runtime_coordinator.h"

#include <cassert>
#include <filesystem>
#include <fstream>

int main() {
    const auto base = std::filesystem::temp_directory_path() / "nsr-runtime-core-test";
    std::error_code error;
    std::filesystem::remove_all(base, error);

    nsr::RuntimeCoordinator coordinator;
    nsr::RuntimeConfig config;
    config.game_directory = base;

    auto status = coordinator.inspect_game(config);
    assert(status.state == nsr::RuntimeState::GameFolderMissing);

    std::filesystem::create_directories(base);
    status = coordinator.inspect_game(config);
    assert(status.state == nsr::RuntimeState::ExecutableMissing);

    {
        std::ofstream executable(base / "NSUNSR.exe", std::ios::binary);
        executable << "test placeholder";
    }

    status = coordinator.inspect_game(config);
    assert(status.state == nsr::RuntimeState::ReadyForIntegration);
    assert(status.executable_path.filename() == "NSUNSR.exe");

    std::filesystem::remove_all(base, error);
    return 0;
}
