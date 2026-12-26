// Standalone Java 21 build and simulation, independent of the game classpath.
const fs = require("node:fs");
const path = require("node:path");
const {execFileSync} = require("node:child_process");
const root = path.resolve(__dirname, "../..");
const version = fs.readFileSync(path.join(root, "gradle.properties"),"utf8").match(/^engine_version=(\S+)/m)[1];
const engine = path.join(root, ".gradle/pyrion-api/maven/dev/kansamu/engine/pyrion-engine", version, `pyrion-engine-${version}.jar`);
const output = path.join(root, "build/boss-engine");
fs.mkdirSync(output, {recursive:true});
const classes = fs.mkdtempSync(path.join(output, "classes-"));
function run(name, args) {
    execFileSync(name, args, {cwd:root, stdio:"inherit"});
}
const cp = [classes,engine].join(path.delimiter);
run("javac", ["--release", "21", "-encoding", "UTF-8", "-cp", cp, "-d", classes, "tools/boss/EngineProbe.java",
    "src/main/java/dev/kansamu/pyrion/StagMove.java", "src/main/java/dev/kansamu/pyrion/WardenMove.java",
    "src/main/java/dev/kansamu/pyrion/ForgeTactics.java",
    "src/main/java/dev/kansamu/pyrion/ForgeSalvo.java", "src/main/java/dev/kansamu/pyrion/ForgeJoints.java"]);
run("java", ["-ea","-cp",cp,"dev.kansamu.pyrion.EngineProbe"]);
