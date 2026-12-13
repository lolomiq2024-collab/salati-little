#!/usr/bin/env bash
# الاستعمال: build_model.sh tiny|base <مجلد الإخراج>
set -euo pipefail
size="$1"; out="$(realpath -m "$2")"; here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
git clone -q --depth 1 --branch v2.0.4 https://github.com/k2-fsa/sherpa-onnx "$work/sherpa"
cd "$work"
# medium-aishell هو الاسم الوحيد الذي يقرأ فيه سكربت التصدير ملفاً محلياً
python "$here/prepare_model.py" "tarteel-ai/whisper-$size-ar-quran" medium-aishell.pt
python sherpa/scripts/whisper/export-onnx.py --model medium-aishell > export.log
mkdir -p "$out"
cp medium-aishell-encoder.int8.onnx "$out/encoder.int8.onnx"
cp medium-aishell-decoder.int8.onnx "$out/decoder.int8.onnx"
cp medium-aishell-tokens.txt "$out/tokens.txt"
ls -l "$out"
