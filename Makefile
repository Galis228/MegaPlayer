.DEFAULT_GOAL := help

.PHONY: help
help:
	@echo "Available targets:"
	@echo "  deps                 Install Java 25 (SDKMAN) and Android SDK (Linux/macOS)"
	@echo "  android-debug         Assemble Android debug APK"
	@echo "  android-debug-clean   Clean and assemble Android debug APK"
	@echo "  android-release       Assemble Android release APK"
	@echo "  android-release-clean Clean and assemble Android release APK"
	@echo "  ios-build             Validate and build iOS framework & Swift files"
	@echo "  ios-test              Run iOS Swift static analysis & syntax verification"
	@echo "  ios-clean             Clean iOS build artifacts"
	@echo "  test                  Run all unit tests"
	@echo "  lint                  Run ktlint checks"
	@echo "  format                Format Kotlin files with ktlint"
	@echo "  clean                 Clean Gradle build artifacts"
	@echo "  clean-all             Clean Gradle and iOS build output"

.PHONY: deps
deps:
	./scripts/deps.sh

.PHONY: android-debug android-debug-clean android-release android-release-clean
android-debug:
	./gradlew :androidApp:assembleStandardDebug

android-debug-clean:
	./gradlew clean :androidApp:assembleStandardDebug

android-release:
	./gradlew :androidApp:assembleStandardRelease

android-release-clean:
	./gradlew clean :androidApp:assembleStandardRelease

.PHONY: ios-project ios-build ios-ipa ios-sim-run ios-test ios-clean
ios-project:
	@echo "Checking Xcode project structure..."
	test -f iosApp/iosApp.xcodeproj/project.pbxproj && echo "✅ iosApp.xcodeproj is ready."

ios-build:
	./scripts/build_ios.sh --sim

ios-ipa:
	./scripts/build_ios.sh --ipa

ios-sim-run:
	./scripts/build_ios.sh --sim --run

ios-test:
	@echo "Testing iOS App Swift syntax integrity..."
	find iosApp -name "*.swift" -print0 | xargs -0 xcrun --sdk iphonesimulator swiftc -target arm64-apple-ios15.0-simulator -parse
	@echo "All iOS Swift files verified successfully."

ios-clean:
	./scripts/build_ios.sh --clean

.PHONY: test lint format
test:
	./gradlew test

lint:
	./gradlew ktlintCheck

format:
	./gradlew ktlintFormat

.PHONY: clean clean-all
clean:
	./gradlew clean

clean-all:
	./gradlew clean
	rm -rf build/ iosApp/build
