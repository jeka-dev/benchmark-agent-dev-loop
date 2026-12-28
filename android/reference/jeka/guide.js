// Writes the build files given by `jeka android: guide`, for the reference application.
const fs = require("fs");
const guide = fs.readFileSync("/tmp/guide.md", "utf8");
const block = kind => guide.match(new RegExp("```" + kind + "\\n([\\s\\S]*?)```"))[1];
fs.writeFileSync("jeka.properties", block("properties").replaceAll("com.example.hello", "com.example.notes").replaceAll("com.example:hello", "com.example:notes"));
// DataStore is not in the guide: the agents have to add it
fs.writeFileSync("jeka.project.deps", block("ini").replace("[compile]\n", "[compile]\nandroidx.datastore:datastore-preferences:1.2.1\n"));
