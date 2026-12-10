(function (global) {
  global.engagementCloudSdkLoaderUsed = true;
  let engagementCloudSdkLoaded = false;
  let sdkCore = null;
  let calls = [];
  let resolveLoaded;
  const sdkLoaded = new Promise((resolve) => (resolveLoaded = resolve));

  const coreFileName = "engagement-cloud-sdk-core.js";
  // The version segment is replaced at build time, so the fallback always matches this script's version.
  const fallbackCoreUrl =
    "https://emartech.github.io/engagement-cloud-sdk/snapshots/engagement-cloud-sdk-core.js";
  const coreUrl = resolveCoreUrl();

  global.EngagementCloud = {
    loaded: sdkLoaded,
    setup: createApiSegment("setup", [
      "enable",
      "disable",
      "isEnabled",
      "setOnContactLinkingFailedCallback",
    ]),
    config: createApiSegment("config", [
      "getApplicationCode",
      "getClientId",
      "getLanguageCode",
      "getApplicationVersion",
      "getSdkVersion",
      "getCurrentSdkState",
      "changeApplicationCode",
      "setLanguage",
      "resetLanguage",
      "getNotificationSettings",
    ]),
    contact: createApiSegment("contact", [
      "link",
      "linkAuthenticated",
      "unlink",
    ]),
    event: createApiSegment("event", ["track"]),
    push: createApiSegment("push", [
      "subscribe",
      "unsubscribe",
      "isSubscribed",
      "getPermissionState",
    ]),
    deepLink: createApiSegment("deepLink", ["track"]),
    events: createApiSegment("events", [
      "once",
      "on",
      "off",
      "removeAllListeners",
    ]),
    embeddedMessaging: createApiSegment("embeddedMessaging", [
      "getCategories",
      "isUnreadFilterActive",
      "getActiveCategoryFilters",
      "filterUnreadOnly",
      "filterByCategories",
    ]),

    registerEventListener: createApiMethods(null, "registerEventListener"),
    recommendation: createApiSegment("recommendation", [
      "requestRecommendation",
    ]),
  };

  const scriptTag = document.createElement("script");
  scriptTag.src = coreUrl;
  scriptTag.async = true;
  scriptTag.onload = async function () {
    sdkCore = global["engagement-cloud-sdk"].EngagementCloud.getInstance();
    resolveLoaded();
    sdkCore
      .initializeSdk()
      .then(async () => {
        engagementCloudSdkLoaded = true;
        await replayCalls();
      })
      .catch((error) => {
        console.error(error);
      });
  };
  scriptTag.onerror = function (error) {
    console.error("SDK loading failed. Error: ", error);
  };

  document.head.appendChild(scriptTag);

  // Load the core from the directory of this script, so CDN and self-hosted setups work the same way.
  function resolveCoreUrl() {
    const currentScript = document.currentScript;
    const entryScriptUrl = currentScript && currentScript.src;
    if (!entryScriptUrl) {
      return fallbackCoreUrl;
    }
    // Resolve against the path only, so slashes in the query or fragment are ignored.
    return new URL(coreFileName, entryScriptUrl).href;
  }

  function createApiMethods(apiSegment, methodName) {
    return async function () {
      let args = Array.prototype.slice.call(arguments);
      if (engagementCloudSdkLoaded && sdkCore && calls.length === 0) {
        const { target, apiMethod } = getTargetAndMethod(
          apiSegment,
          methodName,
        );
        return apiMethod.apply(target, args);
      } else {
        return new Promise((resolve, reject) => {
          calls.push({
            apiSegment: apiSegment,
            method: methodName,
            args: args,
            timestamp: Date.now(),
            resolve: resolve,
            reject: reject,
          });
        });
      }
    };
  }

  function createApiSegment(apiSegment, methods) {
    let gatherer = {};
    for (let i = 0; i < methods.length; i++) {
      gatherer[methods[i]] = createApiMethods(apiSegment, methods[i]);
    }
    return gatherer;
  }

  async function replayCalls() {
    while (calls.length > 0) {
      const call = calls.shift();
      try {
        const { target, apiMethod } = getTargetAndMethod(
          call.apiSegment,
          call.method,
        );
        const result = await apiMethod.apply(target, call.args);
        call.resolve(result);
      } catch (error) {
        console.error("Error replaying call:", call, error);
        call.reject(error);
      }
    }
  }

  function getTargetAndMethod(apiSegment, methodName) {
    const target = apiSegment ? sdkCore[apiSegment] : sdkCore;
    const method = target[methodName];
    if (typeof method === "function") {
      return {
        target: apiSegment ? sdkCore[apiSegment] : sdkCore,
        apiMethod: method,
      };
    } else {
      console.error("No such method found: ", apiSegment + "." + methodName);
      return undefined;
    }
  }
})(window);
