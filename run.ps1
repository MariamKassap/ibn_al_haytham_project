# Usage:  ./run.ps1 server | client | test
param([ValidateSet("server", "client", "test")][string]$what = "server")

$fx  = "C:/Users/Tweety/openjfx-27.0.1_windows-x64_bin-sdk/javafx-sdk-27.0.1/lib"
Set-Location $PSScriptRoot

# compile everything into bin/
$files = Get-ChildItem -Recurse src -Filter *.java | ForEach-Object FullName
javac -d bin --module-path $fx --add-modules javafx.controls $files
if ($LASTEXITCODE -ne 0) { exit 1 }

$cp = "bin;lib/*"
switch ($what) {
    "server" { java -cp $cp server.ServerMain }
    "client" { java -cp $cp --module-path $fx --add-modules javafx.controls --enable-native-access=javafx.graphics client.ClientMain }
    "test"   { java -cp $cp test.LastSeatTest }
}
