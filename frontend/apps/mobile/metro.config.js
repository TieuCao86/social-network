const { getDefaultConfig } = require("expo/metro-config");
const path = require("path");

const config = getDefaultConfig(__dirname);

// Thư viện dùng React context phải là 1 instance duy nhất.
// packages/shared bị pnpm nối vào instance của web, nên ép resolve từ apps/mobile.
const SINGLETONS = ["react", "react-native", "@tanstack/react-query"];
const appRoot = path.join(__dirname, "package.json");

config.resolver.resolveRequest = (context, moduleName, platform) => {
  if (SINGLETONS.some((n) => moduleName === n || moduleName.startsWith(n + "/"))) {
    return context.resolveRequest(
      { ...context, originModulePath: appRoot },
      moduleName,
      platform,
    );
  }
  return context.resolveRequest(context, moduleName, platform);
};

module.exports = config;