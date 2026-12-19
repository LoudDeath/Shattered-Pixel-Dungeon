param(
    [string]$AppId = '2049204',
    [string]$SdkDll = 'build/vk-sdk/steam_api64.dll',
    [string]$Renderer = 'desktop/build/windows-russian-check/game',
    [string]$Destination = 'output/VK-Play-4.0.3-rc4',
    [string]$TestFixture,
    [switch]$Offline
)
$ErrorActionPreference = 'Stop'
Set-Location (Resolve-Path "$PSScriptRoot/../..")
if (Test-Path -LiteralPath $Destination) { throw 'Choose a new output directory.' }
if (!$env:JAVA_HOME) { $env:JAVA_HOME = (Resolve-Path 'desktop/build/jdks/win/jdk-17.0.20.1+1').Path }
if (!$env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME = "$PWD/desktop/build/gradle-home" }
$env:ANDROID_USER_HOME = "$PWD/build/android-home"
$env:Path = "$env:JAVA_HOME/bin;$env:Path"
if ((Get-FileHash -LiteralPath $SdkDll).Hash -ne '7AF7EA67F26B2AF28E64BDE057ED9221E8081E8C4BDC2157A6036FCD9C60EB10') {
    throw 'Expected VK Play 08.97.99.70 Release x64.'
}
if ((Get-FileHash -LiteralPath "$Renderer/opengl32.dll").Hash -ne 'B04DE4541863BC7D8879040A78889C4849C1B1DA2784C4630F734C146C2998CE') {
    throw 'Unexpected Windows renderer.'
}
$options = @('--configure-on-demand','-PvkPlay',':desktop:release','--console=plain')
if ($Offline) { $options += '--offline' }
& .\gradlew.bat @options
if ($LASTEXITCODE) { throw 'Gradle failed.' }

$temp = "build/vk-package-$([guid]::NewGuid().ToString('N'))"
$null = New-Item -ItemType Directory -Path "$temp/input" -Force
$jar = 'desktop-4.0.3-vkplay.jar'
Copy-Item "desktop/build/libs/$jar" "$temp/input/"
$pkg = 'com.shatteredpixel.shatteredpixeldungeon.desktop'
& javac -encoding UTF-8 -cp "$temp/input/$jar" -d "$temp/tests" tools/vkplay/Export.java tools/vkplay/Verify.java
if ($LASTEXITCODE) { throw 'Test compilation failed.' }
$cp = "$temp/tests;$temp/input/$jar"
$modules = 'java.base,java.desktop,java.logging,jdk.unsupported,jdk.crypto.cryptoki,jdk.management'
$check = @($SdkDll)
if ($TestFixture) { $check += $TestFixture }
& java --limit-modules $modules -ea -cp $cp "$pkg.Verify" @check
if ($LASTEXITCODE) { throw 'Achievement tests failed.' }
& java -cp $cp "$pkg.Export" "$temp/achievements"
if ($LASTEXITCODE) { throw 'Catalog export failed.' }

& jlink --add-modules $modules --strip-debug --compress 2 --no-header-files --no-man-pages --strip-native-commands --output "$temp/runtime"
if ($LASTEXITCODE) { throw 'jlink failed.' }
$name = 'Shattered Pixel Dungeon'
& jpackage --type app-image --dest "$temp/image" --input "$temp/input" --name $name --app-version 4.0.3 --main-jar $jar --main-class "$pkg.VkPlayLauncher" --runtime-image "$temp/runtime" --icon desktop/src/main/assets/icons/windows.ico --java-options '-XX:-CreateCoredumpOnCrash'
if ($LASTEXITCODE) { throw 'jpackage failed.' }

$out = (New-Item -ItemType Directory -Path $Destination).FullName
$dist = "$out/distribution"
Copy-Item -LiteralPath "$temp/image/$name" -Destination $dist -Recurse
Copy-Item -LiteralPath $SdkDll -Destination "$dist/steam_api64.dll"
Copy-Item -LiteralPath "$Renderer/opengl32.dll","$Renderer/Software-OpenGL-NOTICE.txt",'LICENSE.txt','tools/vkplay/NOTICE.txt' -Destination $dist
Copy-Item -LiteralPath 'tools/vkplay/jna' -Destination "$dist/jna-notices" -Recurse
Copy-Item -LiteralPath "$temp/achievements" -Destination $out -Recurse
Copy-Item -LiteralPath 'tools/vkplay/Set-AppId.ps1','tools/vkplay/README.md' -Destination $out
& "$out/Set-AppId.ps1" -AppId $AppId
Write-Output $dist
