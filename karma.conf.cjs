const path = require("path");
module.exports = function (config) {
  config.set({
    frameworks: ["jasmine", "webpack"],
    files: [
      { pattern: "src/test/setup.js", watched: false },
      { pattern: "src/test/**/*.spec.@(ts|tsx)", watched: false },
      { pattern: "public/img/**/*", watched: false, included: false, served: true }
    ],
    proxies: { "/img/": "/base/public/img/" },
    preprocessors: { "src/test/**/*.spec.@(ts|tsx)": ["webpack"] },
    webpack: {
      mode: "development",
      devtool: "inline-source-map",
      resolve: { extensions: [".tsx", ".ts", ".js", ".jsx"] },
      module: {
        rules: [
          {
            test: /\.(ts|tsx)$/,
            exclude: /node_modules/,
            use: { loader: "ts-loader", options: { transpileOnly: true, compilerOptions: { jsx: "react-jsx", module: "ESNext" } } }
          },
          { test: /\.css$/, use: "null-loader" }
        ]
      }
    },
    reporters: ["spec", "coverage"],
    specReporter: { suppressSkipped: true, showSpecTiming: true },
    coverageReporter: {
      dir: path.join(__dirname, "coverage"),
      reporters: [
        { type: "html", subdir: "html" },
        { type: "text-summary" },
        { type: "json-summary", subdir: ".", file: "coverage-summary.json" },
        { type: "lcovonly", subdir: ".", file: "lcov.info" }
      ]
    },
    browsers: ["ChromeHeadlessSinSandbox"],
    customLaunchers: {
      ChromeHeadlessSinSandbox: { base: "ChromeHeadless", flags: ["--no-sandbox", "--disable-gpu"] }
    },
    client: { jasmine: { random: false }, clearContext: false },
    singleRun: true,
    browserNoActivityTimeout: 60000
  });
};
