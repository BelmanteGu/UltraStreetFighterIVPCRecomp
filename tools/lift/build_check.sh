#!/bin/sh
# Compiles every lifted file (private/lifted/*.c) for the PC (x86-64, host clang) and for Android (arm64, NDK clang),
# in parallel, and counts the files that fail and the distinct errors. A check that the lifter emits valid C on both
# targets; it does not link or run anything (the runtime does).
# usage: sh tools/lift/build_check.sh [jobs]
set -u
JOBS=${1:-$(nproc)}
NDK=${NDK:-$HOME/Android/Sdk/ndk/28.2.13676358/toolchains/llvm/prebuilt/linux-x86_64/bin}
FLAGS="-O2 -ffp-contract=off -fwrapv -fno-strict-aliasing -Wno-unused-label -Iruntime/include -Iprivate/lifted"
mkdir -p private/obj/x64 private/obj/a64 private/obj/log
export FLAGS NDK
start=$(date +%s)
ls private/lifted/lifted_[0-9]*.c | xargs -P "$JOBS" -I{} sh -c '
  b=$(basename {} .c)
  clang $FLAGS -c {} -o private/obj/x64/$b.o 2> private/obj/log/$b.x64.log || echo "FAIL x64 $b"
  $NDK/clang --target=aarch64-linux-android24 $FLAGS -c {} -o private/obj/a64/$b.o 2> private/obj/log/$b.a64.log || echo "FAIL a64 $b"
' > private/obj/log/fails.txt
end=$(date +%s)
n=$(ls private/lifted/lifted_[0-9]*.c | wc -l)
echo "files: $n, x86-64 objects: $(ls private/obj/x64/*.o | wc -l), arm64 objects: $(ls private/obj/a64/*.o | wc -l), failed: $(wc -l < private/obj/log/fails.txt), $((end - start)) s"
echo "x86-64 .text: $(size -t private/obj/x64/*.o | tail -1 | awk '{print $1}') bytes, arm64 .text: $(size -t private/obj/a64/*.o | tail -1 | awk '{print $1}') bytes"
cat private/obj/log/*.log | grep -E "error:" | sed -E 's/.*error: //' | sort | uniq -c | sort -rn | head -10
