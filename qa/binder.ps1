$src="app/src/main/java/io/fahad/stretch"
javac -encoding UTF-8 -d build/binder qa/binder/*.java tests/DisplayTest.java "$src/Frames.java" "$src/Display.java" "$src/DisplayService.java"
if ($LASTEXITCODE) {throw "Compile failed"}
java -ea -cp build/binder io.fahad.stretch.ServiceFlow
if ($LASTEXITCODE) {throw "Binder regression"}
