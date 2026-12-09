package com.derrex.universalcompiler.data.storage

import com.derrex.universalcompiler.data.model.ProjectType

object ProjectTemplates {

    fun starterFilesFor(type: ProjectType, projectName: String, packageName: String): Map<String, String> {
        val safePkgPath = packageName.replace('.', '/')
        val safeIdent = projectName.replace(Regex("[^A-Za-z0-9_]"), "_").lowercase()
        return when (type) {
            ProjectType.ANDROID_NATIVE_CPP -> mapOf(
                "app/build.gradle.kts" to """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                    }
                    android {
                        namespace = "$packageName"
                        compileSdk = 35
                        defaultConfig {
                            applicationId = "$packageName"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"
                            ndk {
                                abiFilters += listOf("arm64-v8a", "armeabi-v7a")
                            }
                        }
                        externalNativeBuild {
                            cmake {
                                path = file("src/main/cpp/CMakeLists.txt")
                            }
                        }
                    }
                """.trimIndent(),
                "app/src/main/AndroidManifest.xml" to """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application android:label="$projectName">
                            <activity android:name=".MainActivity" android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                "app/src/main/java/$safePkgPath/MainActivity.kt" to """
                    package $packageName

                    import android.app.Activity
                    import android.os.Bundle
                    import android.widget.TextView

                    class MainActivity : Activity() {
                        external fun nativeVersion(): String

                        companion object {
                            init { System.loadLibrary("$safeIdent") }
                        }

                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            val tv = TextView(this)
                            tv.text = nativeVersion()
                            setContentView(tv)
                        }
                    }
                """.trimIndent(),
                "app/src/main/cpp/CMakeLists.txt" to """
                    cmake_minimum_required(VERSION 3.22.1)
                    project("$safeIdent")
                    add_library($safeIdent SHARED native-lib.cpp)
                    find_library(log-lib log)
                    target_link_libraries($safeIdent ${'$'}{log-lib})
                """.trimIndent(),
                "app/src/main/cpp/native-lib.cpp" to """
                    #include <jni.h>
                    #include <string>

                    extern "C" JNIEXPORT jstring JNICALL
                    Java_${packageName.replace('.', '_')}_MainActivity_nativeVersion(
                            JNIEnv* env, jobject /* this */) {
                        std::string greeting = "$projectName JNI Engine Ready";
                        return env->NewStringUTF(greeting.c_str());
                    }
                """.trimIndent()
            )

            ProjectType.ANDROID_KOTLIN -> mapOf(
                "app/build.gradle.kts" to """
                    plugins {
                        id("com.android.application")
                        id("org.jetbrains.kotlin.android")
                    }
                    android {
                        namespace = "$packageName"
                        compileSdk = 35
                        defaultConfig {
                            applicationId = "$packageName"
                            minSdk = 24
                            targetSdk = 35
                            versionCode = 1
                            versionName = "1.0.0"
                        }
                    }
                """.trimIndent(),
                "app/src/main/AndroidManifest.xml" to """
                    <?xml version="1.0" encoding="utf-8"?>
                    <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                        <application android:label="$projectName">
                            <activity android:name=".MainActivity" android:exported="true">
                                <intent-filter>
                                    <action android:name="android.intent.action.MAIN" />
                                    <category android:name="android.intent.category.LAUNCHER" />
                                </intent-filter>
                            </activity>
                        </application>
                    </manifest>
                """.trimIndent(),
                "app/src/main/java/$safePkgPath/MainActivity.kt" to """
                    package $packageName

                    import android.app.Activity
                    import android.os.Bundle
                    import android.widget.TextView

                    class MainActivity : Activity() {
                        override fun onCreate(savedInstanceState: Bundle?) {
                            super.onCreate(savedInstanceState)
                            val label = TextView(this).apply {
                                text = "Hello from $projectName (Kotlin)"
                            }
                            setContentView(label)
                        }
                    }
                """.trimIndent()
            )

            ProjectType.ANDROID_JAVA -> mapOf(
                "app/build.gradle" to """
                    apply plugin: 'com.android.application'

                    android {
                        namespace "$packageName"
                        compileSdk 35
                        defaultConfig {
                            applicationId "$packageName"
                            minSdk 24
                            targetSdk 35
                            versionCode 1
                            versionName "1.0.0"
                        }
                    }
                """.trimIndent(),
                "app/src/main/java/$safePkgPath/MainActivity.java" to """
                    package $packageName;

                    import android.app.Activity;
                    import android.os.Bundle;
                    import android.widget.TextView;

                    public class MainActivity extends Activity {
                        @Override
                        protected void onCreate(Bundle savedInstanceState) {
                            super.onCreate(savedInstanceState);
                            TextView tv = new TextView(this);
                            tv.setText("Hello from $projectName (Java)");
                            setContentView(tv);
                        }
                    }
                """.trimIndent()
            )

            ProjectType.NATIVE_SO_LIBRARY -> mapOf(
                "CMakeLists.txt" to """
                    cmake_minimum_required(VERSION 3.22.1)
                    project("$safeIdent" LANGUAGES C CXX)
                    set(CMAKE_CXX_STANDARD 20)
                    include_directories(include)
                    add_library($safeIdent SHARED src/main.cpp)
                    target_link_libraries($safeIdent log android)
                """.trimIndent(),
                "Android.mk" to """
                    LOCAL_PATH := ${'$'}(call my-dir)
                    include ${'$'}(CLEAR_VARS)
                    LOCAL_MODULE := $safeIdent
                    LOCAL_SRC_FILES := src/main.cpp
                    LOCAL_C_INCLUDES := ${'$'}(LOCAL_PATH)/include
                    LOCAL_LDLIBS := -llog -landroid
                    include ${'$'}(BUILD_SHARED_LIBRARY)
                """.trimIndent(),
                "Application.mk" to """
                    APP_ABI := arm64-v8a armeabi-v7a x86_64
                    APP_PLATFORM := android-24
                    APP_STL := c++_shared
                """.trimIndent(),
                "include/drx_native.h" to """
                    #pragma once
                    #include <stdint.h>

                    #ifdef __cplusplus
                    extern "C" {
                    #endif

                    const char* drx_library_version(void);
                    int32_t drx_compute_checksum(const uint8_t* data, uint32_t len);

                    #ifdef __cplusplus
                    }
                    #endif
                """.trimIndent(),
                "src/main.cpp" to """
                    #include "drx_native.h"
                    #include <android/log.h>

                    #define LOG_TAG "$projectName"

                    const char* drx_library_version(void) {
                        __android_log_print(ANDROID_LOG_INFO, LOG_TAG, "Initialized $projectName");
                        return "1.0.0";
                    }

                    int32_t drx_compute_checksum(const uint8_t* data, uint32_t len) {
                        int32_t acc = 0;
                        for (uint32_t i = 0; i < len; ++i) {
                            acc = (acc * 31) ^ data[i];
                        }
                        return acc;
                    }
                """.trimIndent()
            )

            ProjectType.PAWN_SAMP -> mapOf(
                "gamemodes/$safeIdent.pwn" to """
                    #include <a_samp>
                    #include "../include/drx_utils.inc"

                    #define SERVER_TAG "[DRX]"

                    main() {
                        print("\n----------------------------------");
                        print(" $projectName Gamemode Loaded");
                        print("----------------------------------\n");
                    }

                    public OnGameModeInit() {
                        SetGameModeText("DRX SA-MP Server");
                        AddPlayerClass(0, 1958.3783, 1343.1572, 15.3746, 269.1425, 0, 0, 0, 0, 0, 0);
                        return 1;
                    }

                    public OnPlayerConnect(playerid) {
                        new name[MAX_PLAYER_NAME], msg[128];
                        GetPlayerName(playerid, name, sizeof(name));
                        format(msg, sizeof(msg), "%s Welcome %s to $projectName!", SERVER_TAG, name);
                        SendClientMessage(playerid, 0x8B5CF6FF, msg);
                        return 1;
                    }
                """.trimIndent(),
                "include/drx_utils.inc" to """
                    #if defined _drx_utils_included
                        #endinput
                    #endif
                    #define _drx_utils_included

                    stock IsValidSkinId(skinid) {
                        return (skinid >= 0 && skinid <= 311);
                    }
                """.trimIndent(),
                "pawn.cfg" to "-;+ -(+ -d3 -O2"
            )

            ProjectType.CLEO_AML_PLUGIN -> mapOf(
                "Android.mk" to """
                    LOCAL_PATH := ${'$'}(call my-dir)
                    include ${'$'}(CLEAR_VARS)
                    LOCAL_MODULE := $safeIdent
                    LOCAL_SRC_FILES := main.cpp
                    LOCAL_CFLAGS := -O2 -fvisibility=hidden
                    LOCAL_LDLIBS := -llog -ldl
                    include ${'$'}(BUILD_SHARED_LIBRARY)
                """.trimIndent(),
                "include/mod/amlmod.h" to """
                    #pragma once
                    #define MYMOD(_guid, _name, _version, _author) \
                        extern "C" const char* __mod_guid = _guid;
                """.trimIndent(),
                "main.cpp" to """
                    #include <android/log.h>
                    #include "include/mod/amlmod.h"

                    MYMOD("com.derrex.$safeIdent", "$projectName", "1.0", "DerreX")

                    extern "C" void OnModLoad() {
                        __android_log_print(ANDROID_LOG_INFO, "AML", "$projectName loaded successfully");
                    }
                """.trimIndent()
            )

            ProjectType.ARDUINO_SKETCH -> mapOf(
                "$safeIdent.ino" to """
                    #include <Servo.h>

                    const int LED_PIN = 13;
                    const int BTN_PIN = 2;
                    const int POT_PIN = A0;
                    Servo mainServo;

                    void setup() {
                        Serial.begin(115200);
                        pinMode(LED_PIN, OUTPUT);
                        pinMode(BTN_PIN, INPUT_PULLUP);
                        mainServo.attach(9);
                        Serial.println("DRX Arduino Studio Ready");
                    }

                    void loop() {
                        int potValue = analogRead(POT_PIN);
                        int angle = map(potValue, 0, 1023, 0, 180);
                        mainServo.write(angle);
                        digitalWrite(LED_PIN, digitalRead(BTN_PIN) == LOW ? HIGH : LOW);
                        Serial.print("POT:");
                        Serial.print(potValue);
                        Serial.print(",ANGLE:");
                        Serial.println(angle);
                        delay(150);
                    }
                """.trimIndent()
            )

            ProjectType.WEBSITE_PROJECT -> mapOf(
                "index.html" to """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                        <meta charset="UTF-8" />
                        <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                        <title>$projectName</title>
                        <link rel="stylesheet" href="styles.css" />
                    </head>
                    <body>
                        <header class="drx-nav">
                            <span class="brand">$projectName</span>
                            <nav><a href="#features">Features</a><a href="#build">Build</a></nav>
                        </header>
                        <main class="hero">
                            <h1>Build Faster with DRX</h1>
                            <p>Crafted in DRX Website Studio with real live preview.</p>
                            <button id="ctaBtn">Run Action</button>
                        </main>
                        <script src="app.js"></script>
                    </body>
                    </html>
                """.trimIndent(),
                "styles.css" to """
                    :root {
                        --bg: #09080f;
                        --card: #151324;
                        --accent: #8b5cf6;
                        --text: #f4f4f8;
                    }
                    * { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }
                    body { background: var(--bg); color: var(--text); min-height: 100vh; }
                    .drx-nav { display: flex; justify-content: space-between; align-items: center; padding: 18px 24px; border-bottom: 1px solid #26223d; }
                    .brand { font-weight: 700; color: var(--accent); letter-spacing: 0.04em; }
                    .drx-nav a { color: #c4c2d6; text-decoration: none; margin-left: 16px; font-size: 14px; }
                    .hero { max-width: 680px; margin: 56px auto; padding: 32px; background: var(--card); border-radius: 16px; border: 1px solid #2b2646; text-align: center; }
                    .hero h1 { font-size: 2rem; margin-bottom: 12px; }
                    .hero p { color: #a7a4be; margin-bottom: 24px; line-height: 1.5; }
                    button { background: var(--accent); color: white; border: none; padding: 12px 24px; border-radius: 10px; font-weight: 600; cursor: pointer; }
                """.trimIndent(),
                "app.js" to """
                    document.getElementById('ctaBtn')?.addEventListener('click', () => {
                        console.log('DRX Website Studio interactive event triggered');
                        alert('$projectName interactive script is active!');
                    });
                """.trimIndent()
            )

            ProjectType.EMPTY -> mapOf(
                "README.md" to "# $projectName\n\nCreated with DRX Universal Compiler v2.0.0.\n"
            )
        }
    }

    val buildWorkerServerJs = """
        const express = require('express');
        const multer = require('multer');
        const { spawn } = require('child_process');
        const fs = require('fs');
        const path = require('path');
        const { v4: uuidv4 } = require('uuid');
        const unzipper = require('unzipper');

        const app = express();
        app.use(express.json());
        const upload = multer({ dest: '/tmp/drx-uploads/' });

        const WORKSPACE = process.env.DRX_WORKSPACE || '/workspace/DRXUniversal';
        const jobs = new Map();

        function checkTool(cmd, args = ['--version']) {
          return new Promise((resolve) => {
            const p = spawn(cmd, args);
            let out = '';
            p.stdout.on('data', d => out += d.toString());
            p.stderr.on('data', d => out += d.toString());
            p.on('close', code => resolve({ installed: code === 0, version: out.split('\n')[0]?.trim() || 'unknown' }));
            p.on('error', () => resolve({ installed: false, version: 'not installed' }));
          });
        }

        app.get('/api/toolchains', async (req, res) => {
          const [clang, cmake, ninja, java, gradle, pawncc, arduino] = await Promise.all([
            checkTool('clang', ['--version']),
            checkTool('cmake', ['--version']),
            checkTool('ninja', ['--version']),
            checkTool('java', ['-version']),
            checkTool('gradle', ['--version']),
            checkTool('pawncc', ['-?']),
            checkTool('arduino-cli', ['version'])
          ]);
          res.json({ clang, cmake, ninja, java, gradle, pawncc, arduino });
        });

        app.post('/api/projects/import', upload.single('archive'), async (req, res) => {
          if (!req.file) return res.status(400).json({ error: 'No archive provided' });
          const projectId = req.body.projectId || uuidv4();
          const dest = path.resolve(WORKSPACE, 'Projects', projectId);
          fs.mkdirSync(dest, { recursive: true });
          await fs.createReadStream(req.file.path)
            .pipe(unzipper.Extract({ path: dest }))
            .promise();
          fs.unlinkSync(req.file.path);
          res.json({ projectId, path: dest });
        });

        app.post('/api/build/start', (req, res) => {
          const { projectId, compiler, architecture, buildType, outputFormat } = req.body;
          const jobId = uuidv4();
          const projectDir = path.resolve(WORKSPACE, 'Projects', projectId);
          if (!fs.existsSync(projectDir)) {
            return res.status(404).json({ error: 'Project not found on worker. Import project first.' });
          }
          const job = { id: jobId, status: 'RUNNING', stage: 6, logs: [], exitCode: null, outputPath: null };
          jobs.set(jobId, job);

          let cmd = 'gradle';
          let args = [buildType === 'RELEASE' ? 'assembleRelease' : 'assembleDebug'];
          if (compiler === 'pawncc') {
            cmd = 'pawncc';
            args = ['gamemodes/main.pwn'];
          } else if (compiler === 'clang') {
            cmd = 'cmake';
            args = ['-B', 'build', '-S', '.'];
          } else if (compiler === 'arduino-cli') {
            cmd = 'arduino-cli';
            args = ['compile', '--fqbn', req.body.fqbn || 'arduino:avr:uno', '.'];
          }

          const proc = spawn(cmd, args, { cwd: projectDir });
          job.proc = proc;
          proc.stdout.on('data', d => job.logs.push(d.toString()));
          proc.stderr.on('data', d => job.logs.push(d.toString()));
          proc.on('close', code => {
            job.exitCode = code;
            job.status = code === 0 ? 'SUCCESS' : 'FAILED';
            job.stage = 11;
          });
          proc.on('error', err => {
            job.logs.push('Spawn error: ' + err.message);
            job.exitCode = -1;
            job.status = 'FAILED';
          });
          res.json({ jobId });
        });

        app.get('/api/build/status/:id', (req, res) => {
          const job = jobs.get(req.params.id);
          if (!job) return res.status(404).json({ error: 'Job not found' });
          res.json({ id: job.id, status: job.status, stage: job.stage, exitCode: job.exitCode });
        });

        app.get('/api/build/logs/:id', (req, res) => {
          const job = jobs.get(req.params.id);
          if (!job) return res.status(404).json({ error: 'Job not found' });
          res.json({ logs: job.logs });
        });

        app.post('/api/build/cancel', (req, res) => {
          const job = jobs.get(req.body.jobId);
          if (job && job.proc) { job.proc.kill('SIGTERM'); job.status = 'CANCELLED'; }
          res.json({ cancelled: true });
        });

        app.get('/api/build/download/:id', (req, res) => {
          const job = jobs.get(req.params.id);
          if (!job || !job.outputPath || !fs.existsSync(job.outputPath)) {
            return res.status(404).json({ error: 'Compiled artifact not found' });
          }
          res.download(job.outputPath);
        });

        app.get('/api/build/history', (req, res) => {
          const list = Array.from(jobs.values()).map(j => ({
            id: j.id, status: j.status, stage: j.stage, exitCode: j.exitCode
          }));
          res.json({ history: list });
        });

        const PORT = process.env.PORT || 3080;
        app.listen(PORT, () => console.log('DRX Build Worker listening on port ' + PORT));
    """.trimIndent()

    val buildWorkerDockerfile = """
        FROM ubuntu:24.04
        ENV DEBIAN_FRONTEND=noninteractive
        RUN apt-get update && apt-get install -y \
            curl unzip git openjdk-17-jdk clang lldb cmake ninja-build make nodejs npm \
            && rm -rf /var/lib/apt/lists/*
        WORKDIR /app
        COPY package.json server.js ./
        RUN npm install --production
        EXPOSE 3080
        CMD ["node", "server.js"]
    """.trimIndent()

    val buildWorkerPackageJson = """
        {
          "name": "drx-build-worker",
          "version": "2.0.0",
          "description": "DRX Universal Compiler real Linux build worker backend",
          "main": "server.js",
          "dependencies": {
            "express": "^4.19.2",
            "multer": "^1.4.5-lts.1",
            "unzipper": "^0.12.3",
            "uuid": "^10.0.0"
          }
        }
    """.trimIndent()
}
