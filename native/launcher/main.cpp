#include "core/runtime_coordinator.h"

#include <iostream>

int main(int argc, char** argv) {
    if (argc != 2) {
        std::cerr << "Usage: nsr-runtime-check <game-directory>\n";
        return 2;
    }

    nsr::RuntimeConfig config;
    config.game_directory = argv[1];

    const nsr::RuntimeCoordinator coordinator;
    const auto status = coordinator.inspect_game(config);

    std::cout << "NSR Runtime Core 0.1.0\n"
              << "State: " << nsr::to_string(status.state) << '\n'
              << status.message << '\n';

    if (!status.executable_path.empty()) {
        std::cout << "Executable: " << status.executable_path.string() << '\n';
    }

    return status.state == nsr::RuntimeState::ReadyForIntegration ? 0 : 1;
}
