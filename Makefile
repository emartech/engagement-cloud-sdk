.PHONY: api-check api-dump api-check-swift api-dump-swift build build-ios-debug build-pipeline build-android build-ios build-ios-all-archtypes build-js-html build-web check-env clean create-apks help lint pipeline-android pipeline-js pipeline-ios prepare-release prepare-local-spm publish-android publish-ios-spm publish-npm release release-locally stage-maven-central test test-android test-android-firebase test-ios test-sdk-loader test-web add-privacy-manifest-to-frameworks assemble-npm-package fix-npm-typescript-declarations
.DEFAULT_GOAL := help
SHELL := /bin/bash

ifneq (,$(wildcard .env))
include .env
export
endif

REQUIRED_VARS := $(shell cat .env.example | sed 's/=.*//' | xargs)
check-env:
	@MISSING_VARS=""; \
	for var in $(REQUIRED_VARS); do \
		if [ -z "$${!var+x}" ]; then \
			MISSING_VARS="$$MISSING_VARS $$var"; \
		fi; \
	done; \
	if [ -n "$$MISSING_VARS" ]; then \
		echo "Missing environment variables:$$MISSING_VARS"; \
		echo "Please set them in your .env file or as system environment variables. Check https://secret.emarsys.net/cred/detail/18243/"; \
		exit 1; \
	fi
help:
	@echo "Available targets:"
	@echo "  build-android               - Build Android artifacts"
	@echo "  build-ios                   - Build iOS artifacts"
	@echo "  build-js-html               - Build JS artifacts"
	@echo "  lint                        - Run lint"
	@echo "  api-check                   - Check public ABI against the committed dumps (see COMPATIBILITY.md)"
	@echo "  api-dump                    - Update the committed public ABI dumps (see COMPATIBILITY.md)"
	@echo "  api-check-swift             - Check the public Swift API of the iOS frameworks against the committed dumps (see COMPATIBILITY.md)"
	@echo "  api-dump-swift              - Update the committed public Swift API dumps (see COMPATIBILITY.md)"
	@echo "  test                        - Run all tests"
	@echo "  prepare-local-spm           - Build local iOS frameworks for iosApp testing (no Privacy Manifest)"
	@echo "  add-privacy-manifest-to-frameworks - Add Privacy Manifest to release XCFrameworks (run after building release frameworks)"
	@echo "  publish-maven               - Publish to GitHub Packages (Maven)"
	@echo "  publish-npm                 - Publish to GitHub Packages (NPM)"
	@echo "  publish-ios-spm             - Publish iOS SPM"

clean-dist:
	@rm -rf dist

build: check-env
	@./gradlew assemble

build-pipeline: check-env
	@./gradlew assemble

clean: check-env
	@./gradlew clean

create-apks: check-env
	@./gradlew :androidApp:assembleRelease

test: check-env test-android test-web test-ios

build-js-html: check-env
	@./gradlew :engagement-cloud-sdk:jsBrowserDistribution \
		-Pjs.variant=html \
		-x :composeApp:jsBrowserDistribution

build-web: build-js-html

test-web: check-env test-sdk-loader
	@./gradlew :engagement-cloud-sdk:jsBrowserTest \
		-Pjs.variant=html \
		-x :composeApp:jsBrowserTest

test-sdk-loader: check-env
	@./gradlew :engagement-cloud-sdk:sdkLoaderTest

build-android: check-env
	@./gradlew \
		:engagement-cloud-sdk:assembleAndroidMain \
		:engagement-cloud-sdk-android-fcm:assembleRelease \
		:engagement-cloud-sdk-android-hms:assembleRelease

test-android: check-env
	@./gradlew \
		:engagement-cloud-sdk:testAndroidHostTest \
		:engagement-cloud-sdk:connectedAndroidDeviceTest \
		:engagement-cloud-sdk-android-fcm:testDebugUnitTest \
		:engagement-cloud-sdk-android-hms:testDebugUnitTest

build-ios-all-archtypes: check-env
	@./gradlew \
		:engagement-cloud-sdk:assembleEngagementCloudSDKReleaseXCFramework \
		:ios-notification-service:assembleEngagementCloudNotificationServiceReleaseXCFramework

build-ios: check-env
	@./gradlew :engagement-cloud-sdk:iosArm64Binaries

test-ios: check-env
	@./gradlew :engagement-cloud-sdk:iosX64Test

test-android-firebase: check-env
	@gcloud firebase test android run \
		--type instrumentation \
		--app engagement-cloud-sdk/build/outputs/apk/debug/engagement-cloud-sdk-debug.apk \
		--test engagement-cloud-sdk/build/outputs/apk/androidTest/debug/engagement-cloud-sdk-debug-androidTest.apk \
		--device model=Pixel3,version=30,locale=en,orientation=portrait

lint: check-env
	@./gradlew \
		:engagement-cloud-sdk-android-fcm:lintRelease \
		:engagement-cloud-sdk-android-hms:lintRelease

# Binary compatibility validation (Kotlin Gradle plugin). Uses the JS variant published to Maven (canvas).
# Run on macOS: other hosts cannot compile the iOS targets.
api-check: check-env
	@./gradlew checkKotlinAbi -Pjs.variant=canvas

api-dump: check-env
	@./gradlew updateKotlinAbi -Pjs.variant=canvas

# Swift API validation with Apple's swift-api-digester (Xcode toolchain). It reads the Swift/Obj-C interface that Swift
# consumers see, including the SKIE-generated Swift and @ObjCName names. Needs macOS and the same Xcode version that
# produced the committed dumps (see COMPATIBILITY.md). The target is the frameworks' minimum iOS version
# (Kotlin/Native default, check `otool -l` LC_BUILD_VERSION after Kotlin upgrades). $(1) = Gradle module, $(2) = framework (= Swift module) name.
SWIFT_API_TARGET := arm64-apple-ios15.0
swift-digester = xcrun swift-api-digester -module $(2) -target $(SWIFT_API_TARGET) \
	-sdk "$$(xcrun --sdk iphoneos --show-sdk-path)" -F $(1)/build/bin/iosArm64/debugFramework

build-ios-debug: check-env
	@./gradlew \
		:engagement-cloud-sdk:linkDebugFrameworkIosArm64 \
		:ios-notification-service:linkDebugFrameworkIosArm64

# -diagnose-sdk only prints breakages as warnings and still exits 0 (-error-on-abi-breakage works only in -abi mode, which
# skips the Obj-C header API), so a non-zero exit status or any output fails the check.
define swift-api-check
	@out=$$($(call swift-digester,$(1),$(2)) -diagnose-sdk -compiler-style-diags \
		-baseline-path $(1)/api/ios/$(2).json 2>&1); status=$$?; \
	if [ $$status -ne 0 ] || [ -n "$$out" ]; then \
		echo "$$out"; \
		echo "ERROR: Swift API check failed for $(2) (breaking change or digester error), see COMPATIBILITY.md"; \
		exit 1; \
	fi
endef

api-check-swift: build-ios-debug
	$(call swift-api-check,engagement-cloud-sdk,EngagementCloudSDK)
	$(call swift-api-check,ios-notification-service,EngagementCloudSDKNotificationService)

# A successful dump prints nothing. If the module can't be loaded the digester still exits 0 and writes an empty
# NO_MODULE dump, so any output or a non-zero exit status fails.
define swift-api-dump
	@out=$$($(call swift-digester,$(1),$(2)) -dump-sdk -avoid-location -avoid-tool-args \
		-o $(1)/api/ios/$(2).json 2>&1); status=$$?; \
	if [ $$status -ne 0 ] || [ -n "$$out" ]; then \
		echo "$$out"; \
		echo "ERROR: Swift API dump failed for $(2)"; \
		exit 1; \
	fi
endef

api-dump-swift: build-ios-debug
	@mkdir -p engagement-cloud-sdk/api/ios ios-notification-service/api/ios
	$(call swift-api-dump,engagement-cloud-sdk,EngagementCloudSDK)
	$(call swift-api-dump,ios-notification-service,EngagementCloudSDKNotificationService)

prepare-local-spm: check-env
	@./gradlew \
		-PENABLE_PUBLISHING=true \
		spmDevBuild && \
		cp -f "./spmLocalRelease/Package.swift" "./Package.swift" && \
		echo "Local Swift Package is prepared."

add-privacy-manifest-to-frameworks:
	@echo "Adding Privacy Manifest to release XCFrameworks..."
	@PRIVACY_MANIFEST="engagement-cloud-sdk/src/iosMain/resources/PrivacyInfo.xcprivacy"; \
	if [ ! -f "$$PRIVACY_MANIFEST" ]; then \
		echo "Error: Privacy Manifest not found at $$PRIVACY_MANIFEST"; \
		exit 1; \
	fi; \
	find engagement-cloud-sdk/build/XCFrameworks/release -name "EngagementCloudSDK.framework" -type d | while read framework; do \
		echo "  → $$framework"; \
		cp "$$PRIVACY_MANIFEST" "$$framework/"; \
	done; \
	echo "Privacy Manifest added to all framework variants"

publish-maven: check-env
	@./gradlew \
		-PENABLE_PUBLISHING=true \
		:engagement-cloud-sdk:publishAllPublicationsToGitHubPackagesRepository \
		:engagement-cloud-sdk-android-fcm:publishMavenPublicationToGitHubPackagesRepository \
		:engagement-cloud-sdk-android-hms:publishMavenPublicationToGitHubPackagesRepository

publish-maven-ios: check-env
	@./gradlew \
		-PENABLE_PUBLISHING=true \
		:engagement-cloud-sdk:publishIosArm64PublicationToGitHubPackagesRepository \
		:engagement-cloud-sdk:publishIosX64PublicationToGitHubPackagesRepository \
		:engagement-cloud-sdk:publishIosSimulatorArm64PublicationToGitHubPackagesRepository \
		:ios-notification-service:publishIosArm64PublicationToGitHubPackagesRepository \
		:ios-notification-service:publishIosX64PublicationToGitHubPackagesRepository \
		:ios-notification-service:publishIosSimulatorArm64PublicationToGitHubPackagesRepository \
		:ios-notification-service:publishKotlinMultiplatformPublicationToGitHubPackagesRepository

publish-npm: check-env
	@cd dist/npm && npm publish --registry https://npm.pkg.github.com

publish-ios-spm: check-env
	@./gradlew kmmBridgePublish \
		-PNATIVE_BUILD_TYPE='RELEASE' \
		-PGITHUB_ARTIFACT_RELEASE_ID=$(GITHUB_ARTIFACT_RELEASE_ID) \
		-PGITHUB_PUBLISH_TOKEN=$(GITHUB_TOKEN) \
		-PGITHUB_REPO=$(GITHUB_REPO) \
		-PENABLE_PUBLISHING=true \
		--no-daemon

prepare-release: check-env
	@./gradlew base64EnvToFile -PpropertyName=SONATYPE_SIGNING_SECRET_KEY_RING_FILE_BASE64 -Pfile=./secring.asc.gpg

release: check-env prepare-release
	@./gradlew assembleRelease publishToMavenCentral -PPROMOTE_TO_MAVEN_CENTRAL=true

release-locally: check-env prepare-release
	@./gradlew assembleRelease publishToMavenLocal -PPROMOTE_TO_MAVEN_CENTRAL=true

stage-maven-central: check-env prepare-release
	@./gradlew publishToMavenCentral \
		-PPROMOTE_TO_MAVEN_CENTRAL=true \
		-PENABLE_PUBLISHING=true \
		--no-daemon

pipeline-android: check-env
	@./gradlew \
		:engagement-cloud-sdk:assembleAndroidMain \
		:engagement-cloud-sdk-android-fcm:assembleRelease \
		:engagement-cloud-sdk-android-hms:assembleRelease \
		:engagement-cloud-sdk-android-fcm:lintRelease \
		:engagement-cloud-sdk-android-hms:lintRelease \
		:engagement-cloud-sdk:testAndroidHostTest \
		:engagement-cloud-sdk-android-fcm:testDebugUnitTest \
		:engagement-cloud-sdk-android-hms:testDebugUnitTest \
		$(if $(filter true,$(PUBLISH)), \
			:engagement-cloud-sdk:publishKotlinMultiplatformPublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk:publishAndroidPublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk:publishJsPublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk:publishIosArm64PublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk:publishIosX64PublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk:publishIosSimulatorArm64PublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk-android-fcm:publishMavenPublicationToGitHubPackagesRepository \
			:engagement-cloud-sdk-android-hms:publishMavenPublicationToGitHubPackagesRepository) \
		-Pjs.variant=canvas \
		-PENABLE_PUBLISHING=$(PUBLISH) \
		--no-daemon

pipeline-js: check-env
	@./gradlew \
		:web-push-service-worker:jsBrowserDistribution \
		:engagement-cloud-sdk:jsBrowserDistribution \
		:engagement-cloud-sdk:jsBrowserTest \
		-Pjs.variant=html \
		-x :composeApp:jsBrowserDistribution \
		-x :composeApp:jsBrowserTest \
		--no-daemon

# Post-processes the generated TypeScript declarations:
# - makes the __doNotUseOrImplementIt brand fields optional
# - drops the deprecated `initHook` declarations. Ktor and cryptography-kotlin both export a hidden `initHook`
#   (startup registration); in our single bundle they end up as duplicate declarations, which is invalid TypeScript.
fix-npm-typescript-declarations:
	@echo "Fixing TypeScript declarations in .d.mts (optional brand fields, no duplicate initHook)..."
	@mkdir -p dist/npm
	@set -o pipefail; sed -e 's/readonly __doNotUseOrImplementIt/__doNotUseOrImplementIt?/g' \
		engagement-cloud-sdk/build/compileSync/js/main/productionExecutable/kotlin/EngagementCloudSDK-engagement-cloud-sdk.d.mts \
	| awk ' \
		/^\/\*\* @deprecated *\*\/$$/ { if (held != "") print held; held = $$0; next } \
		held != "" && /^export declare const initHook:/ { held = ""; skip = ($$0 !~ /};$$/); next } \
		held != "" { print held; held = "" } \
		skip { if ($$0 ~ /^};$$/) skip = 0; next } \
		{ print } \
		END { if (held != "") print held }' \
		> dist/npm/EngagementCloudSDK-engagement-cloud-sdk.d.mts

assemble-npm-package: fix-npm-typescript-declarations
	@cp engagement-cloud-sdk/build/compileSync/js/main/productionExecutable/kotlin/EngagementCloudSDK-engagement-cloud-sdk.mjs dist/npm/ && \
	cp engagement-cloud-sdk/build/compileSync/js/main/productionExecutable/kotlin/EngagementCloudSDK-engagement-cloud-sdk.mjs.map dist/npm/ && \
	cp engagement-cloud-sdk/build/tmp/jsPublicPackageJson/package.json dist/npm/ && \
	cp README.md dist/npm/

pipeline-ios: check-env
	@./gradlew \
		:engagement-cloud-sdk:iosX64Test \
		$(if $(filter true,$(PUBLISH)), \
			:engagement-cloud-sdk:assembleEngagementCloudSDKReleaseXCFramework \
			:ios-notification-service:assembleEngagementCloudNotificationServiceReleaseXCFramework) \
		-PNATIVE_BUILD_TYPE='$(if $(filter true,$(PUBLISH)),RELEASE,DEBUG)' \
		$(if $(filter true,$(PUBLISH)),-PENABLE_PUBLISHING=true) \
		--no-daemon