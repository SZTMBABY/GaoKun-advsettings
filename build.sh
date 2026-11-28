#!/bin/sh
# 构建脚本：aapt2 编译资源 → javac → d8 → 打包 → zipalign → apksigner
#
# 依赖通过环境变量指定，未指定时用 PATH 上的同名工具：
#   ANDROID_JAR       android.jar（API 28+，用于 aapt2 link / javac / d8 --lib）
#   R8_JAR            含 com.android.tools.r8.D8 的 r8.jar
#   AAPT2             aapt2 可执行文件（默认 aapt2）
#   XPOSED_API_JAR    Xposed API 82（compileOnly，运行时由 LSPosed 提供）
#   ANDROIDX_PREF_JAR androidx.preference 1.2.x（compileOnly，运行时由系统设置提供）
#   KEYSTORE          签名 keystore（默认 ./ksign.jks；请勿提交到仓库）
#   KS_ALIAS          密钥别名（可选，默认取 keystore 中第一个）
#   KS_PASS           口令，通过 --ks-pass env: / --key-pass env: 传入，不会出现在命令行里
#
# 用法示例：
#   ANDROID_JAR=$SDK/platforms/android-33/android.jar \
#   R8_JAR=tools/r8.jar XPOSED_API_JAR=tools/api-82.jar \
#   ANDROIDX_PREF_JAR=tools/androidx-preference-1.2.1.jar \
#   KS_PASS=****** ./build.sh
set -e
cd "$(dirname "$0")"

SDK="${ANDROID_JAR:?请设置 ANDROID_JAR 指向 android.jar}"
R8="${R8_JAR:?请设置 R8_JAR 指向 r8.jar（含 D8）}"
AAPT2="${AAPT2:-aapt2}"
XPOSED="${XPOSED_API_JAR:?请设置 XPOSED_API_JAR 指向 Xposed api-82.jar}"
AXP="${ANDROIDX_PREF_JAR:?请设置 ANDROIDX_PREF_JAR 指向 androidx.preference jar}"
KS="${KEYSTORE:-ksign.jks}"
: "${KS_PASS:?请设置 KS_PASS（签名口令），不要写进仓库}"

[ -f "$KS" ] || { echo "找不到 keystore：$KS" >&2; exit 1; }
ALIAS_ARG=""
[ -n "$KS_ALIAS" ] && ALIAS_ARG="--ks-key-alias $KS_ALIAS"

rm -rf build
mkdir -p build/classes build/dex

[ -f assets/eta_advsettings.zip ] || \
    echo "提示：未找到 assets/eta_advsettings.zip，App 内「模块」页将没有可安装的内置模块包"

echo "[1/6] 编译资源"
$AAPT2 compile --dir res -o build/res.zip

echo "[2/6] 链接资源"
$AAPT2 link -o build/base.apk -I "$SDK" --manifest AndroidManifest.xml \
    build/res.zip -A assets --min-sdk-version 28 --target-sdk-version 33 --auto-add-overlay

echo "[3/6] javac"
javac -nowarn -source 11 -target 11 -encoding UTF-8 -classpath "$SDK:$XPOSED:$AXP" \
    -d build/classes $(find src -name '*.java')

echo "[4/6] d8"
java -cp "$R8" com.android.tools.r8.D8 --lib "$SDK" --min-api 28 \
    --output build/dex $(find build/classes -name '*.class')

echo "[5/6] 打包"
(cd build/dex && zip -q ../base.apk classes.dex)

echo "[6/6] 对齐与签名"
zipalign -f 4 build/base.apk build/aligned.apk
apksigner sign --ks "$KS" $ALIAS_ARG --ks-pass env:KS_PASS --key-pass env:KS_PASS \
    --out build/advsettings.apk build/aligned.apk
apksigner verify --print-certs build/advsettings.apk | head -3
ls -la build/advsettings.apk
