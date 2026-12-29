#!/bin/bash
# On a GitHub runner: access to KVM, for the containers too, and the emulator of the acceptance test.
set -e
echo 'KERNEL=="kvm", GROUP="kvm", MODE="0666", OPTIONS+="static_node=kvm"' | sudo tee /etc/udev/rules.d/99-kvm4all.rules
sudo udevadm control --reload-rules
sudo udevadm trigger --name-match=kvm
sudo chmod 666 /dev/kvm
(yes || true) | "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install platform-tools emulator "build-tools;36.0.0" "system-images;android-34;default;x86_64" > /dev/null
# Room for the images and the emulators
sudo rm -rf /usr/share/dotnet /opt/ghc /usr/local/.ghcup "$ANDROID_HOME/ndk"
df -h /
