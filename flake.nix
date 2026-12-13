{
  description = "Tools for building, testing and publishing the launcher";

  inputs.nixpkgs.url = "github:nixos/nixpkgs/nixos-unstable";

  outputs =
    { nixpkgs, ... }:
    let
      inherit (nixpkgs) lib;

      shell =
        pkgs: extraEnv:
        pkgs.mkShellNoCC {
          packages = [
            pkgs.android-tools
            pkgs.gh
            pkgs.just
            pkgs.python3
            pkgs.shellcheck
          ];

          env = {
            LAUNCHER_SHELL = "1";
            JAVA_HOME = pkgs.jdk25_headless.home;
          }
          // extraEnv
          // lib.optionalAttrs pkgs.stdenv.hostPlatform.isLinux {
            # NixOS has no system libraries for the SDK's emulator to find, so nix-ld gives it these.
            NIX_LD_LIBRARY_PATH = lib.makeLibraryPath (emulatorLibraries pkgs);
          };
        };

      emulatorLibraries = pkgs: [
        pkgs.dbus
        pkgs.expat
        pkgs.libbsd
        pkgs.libdrm
        pkgs.libgbm
        pkgs.libice
        pkgs.libpng
        pkgs.libpulseaudio
        pkgs.libsm
        pkgs.libuuid
        pkgs.libx11
        pkgs.libxcb
        pkgs.libxext
        pkgs.libxi
        pkgs.libxkbfile
        pkgs.nspr
        pkgs.nss
        pkgs.stdenv.cc.cc
        pkgs.zlib
      ];

      storeEnv = pkgs: {
        CHROMIUM = pkgs.playwright-driver.components.chromium-headless-shell;
        # Lawnicons themes the icons Google's apps leave plain.
        LAWNICONS = pkgs.fetchurl {
          url = "https://github.com/LawnchairLauncher/lawnicons/releases/download/v2.19.0/Lawnicons.2.19.0.apk";
          hash = "sha256-XtZ6AzjCB70PjEQ5Le266NBEn+9cjXc6ICRR1Cu9jN0=";
        };
      };
    in
    {
      devShells = lib.genAttrs [ "x86_64-linux" "aarch64-linux" "aarch64-darwin" ] (
        system:
        let
          pkgs = nixpkgs.legacyPackages.${system};
        in
        {
          default = shell pkgs { };
          store = shell pkgs (storeEnv pkgs);
        }
      );
    };
}
