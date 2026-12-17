// Standalone Java 21 build and simulation, independent of the game classpath.
const fs = require("node:fs");
const path = require("node:path");
const {execFileSync} = require("node:child_process");
const root = path.resolve(__dirname, "../..");
const source = path.join(root, "src/boss-engine/src/main/java/dev/kansamu/boss");
const output = path.join(root, "build/boss-engine");
fs.mkdirSync(output, {recursive:true});
const classes = fs.mkdtempSync(path.join(output, "classes-"));
function run(name, args) {
    execFileSync(name, args, {cwd:root, stdio:"inherit"});
}
const sources = fs.readdirSync(source).filter(name => name.endsWith(".java")).map(name => path.join(source,name));
run("javac", ["--release", "21", "-encoding", "UTF-8", "-d", classes, ...sources]);
run("jar", ["--create", "--file", path.join(output,"pyrion-boss-core.jar"), "-C", classes, "."]);
run("javac", ["--release", "21", "-cp", classes, "-d", classes, "tools/boss/EngineProbe.java",
    "src/main/java/dev/kansamu/pyrion/StagMove.java", "src/main/java/dev/kansamu/pyrion/WardenMove.java",
    "src/main/java/dev/kansamu/pyrion/ForgeTactics.java",
    "src/main/java/dev/kansamu/pyrion/ForgeSalvo.java", "src/main/java/dev/kansamu/pyrion/ForgeJoints.java"]);
run("java", ["-ea","-cp",classes,"dev.kansamu.pyrion.EngineProbe"]);
