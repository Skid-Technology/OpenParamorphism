<h1 align="center">NEW LINKS - SKID SOLUTIONS GIT</h1>
<h2 align="center">
  All repositories: <a href="https://git.skidsolutions.xyz/Skid-Technology">https://git.skidsolutions.xyz/Skid-Technology</a><br>
  This repository: <a href="https://git.skidsolutions.xyz/Skid-Technology/OpenParamorphism">https://git.skidsolutions.xyz/Skid-Technology/OpenParamorphism</a>
</h2>

<hr>

<p align="center">
  <img src="assets/ss.png" alt="Skid Solutions Banner" width="350" />
  <br><br>
  <a href="https://discord.gg/skidsolutions">
    <img src="https://img.shields.io/badge/Discord-Skid%20Solutions-18181b?style=for-the-badge&logo=discord&logoColor=ffffff&labelColor=09090b" alt="Discord" />
  </a>
  <img src="https://img.shields.io/badge/Version-1.3--beta--hotfix-27272a?style=for-the-badge&labelColor=09090b" alt="Version 1.3-beta-hotfix" />
  <img src="https://img.shields.io/badge/Java-17-3f3f46?style=for-the-badge&logo=openjdk&logoColor=ffffff&labelColor=09090b" alt="Java 17" />
  <img src="https://img.shields.io/badge/Gradle-8.14.3-52525b?style=for-the-badge&logo=gradle&logoColor=ffffff&labelColor=09090b" alt="Gradle 8.14.3" />
</p>

<p align="center">
  <a href="https://discord.gg/skidsolutions">https://discord.gg/skidsolutions</a>
</p>

<p align="center">
  <img src="assets/divider.svg" alt="" width="720" />
</p>

<p align="center">
  <img src="assets/jak.jpg" alt="jak" height="150" />
  <img src="assets/hack.jpg" alt="hack" height="150" />
  <img src="assets/deobf2.png" alt="deobf2" height="150" />
  <img src="assets/deobf.jpg" alt="deobf" height="150" />
</p>

<p align="center">
  <sub>This is not a reconstruction nor a remake.</sub>
</p>

<p align="center">
  <img src="assets/divider.svg" alt="" width="720" />
</p>

## How to build

### Prerequisites
- **Java Development Kit**: JDK 17 (the Gradle wrapper 8.14.3 does not run on newer JDKs)

### Building OpenParamorphism

Run from this folder:

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"

.\gradlew.bat clean build
```

Generated `build/libs/`:
- `OpenParamorphism-1.3-beta-hotfix.jar`
- `OpenParamorphism-1.3-beta-hotfix-sources.jar`

### Running

```powershell
java -jar build\libs\OpenParamorphism-1.3-beta-hotfix.jar <configFile>
```
