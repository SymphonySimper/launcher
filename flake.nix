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
        STORE_APPS = pkgs.linkFarm "store-apps" (storeApps pkgs);
      };

      # Lawnicons themes the icons Google's apps leave plain. The others fill the drawer like a phone in use.
      storeApps = pkgs: {
        "lawnicons.apk" = pkgs.fetchurl {
          url = "https://github.com/LawnchairLauncher/lawnicons/releases/download/v2.19.0/Lawnicons.2.19.0.apk";
          hash = "sha256-XtZ6AzjCB70PjEQ5Le266NBEn+9cjXc6ICRR1Cu9jN0=";
        };
        "aegis.apk" = pkgs.fetchurl {
          url = "https://github.com/beemdevelopment/Aegis/releases/download/v3.4.3/aegis-v3.4.3.apk";
          hash = "sha256-+gkckZEsDVbsNVM5T6xBWPmp0XjpO8uzVBlgHXiMtSg=";
        };
        "music-player.apk" = pkgs.fetchurl {
          url = "https://github.com/FossifyOrg/Music-Player/releases/download/1.8.6/musicplayer-19-foss-release.apk";
          hash = "sha256-vcKtxOdTmYOO69pxtTkGkCq32y34Z02fhwC7hbF8e5I=";
        };
        "antennapod.apk" = pkgs.fetchurl {
          # F-Droid moves older versions to its archive.
          urls = [
            "https://f-droid.org/repo/de.danoeh.antennapod_3130095.apk"
            "https://f-droid.org/archive/de.danoeh.antennapod_3130095.apk"
          ];
          hash = "sha256-YevF5/uoDGceInNj3UO2LuChtXKl3LZlk4d6kTF2W5U=";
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
