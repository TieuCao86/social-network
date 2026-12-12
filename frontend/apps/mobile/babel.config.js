const path = require("path");

const SHARED_DIR = path.resolve(__dirname, "../../packages/shared");

module.exports = function (api) {
  api.cache(true);
  return {
    presets: [
      [
        "babel-preset-expo",
        {
          "react-compiler": {
            // Chỉ compile code của app, bỏ qua packages/shared
            sources: (filename) => !filename.startsWith(SHARED_DIR),
          },
        },
      ],
    ],
  };
};