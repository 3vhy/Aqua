#!/usr/bin/env bash
# A very small shader pack (it tints the picture a little) for the tests with Iris; chosen, but switched off at first.
#   tools/make_test_shaderpack.sh <game directory>
set -euo pipefail
mkdir -p "$1/shaderpacks/aqua_test/shaders" "$1/config"
cat > "$1/shaderpacks/aqua_test/shaders/final.vsh" <<'V'
#version 120
varying vec2 uv;
void main() { gl_Position = ftransform(); uv = gl_MultiTexCoord0.st; }
V
cat > "$1/shaderpacks/aqua_test/shaders/final.fsh" <<'F'
#version 120
uniform sampler2D colortex0;
varying vec2 uv;
void main() { gl_FragColor = vec4(texture2D(colortex0, uv).rgb * vec3(1.0, 0.92, 0.8), 1.0); }
F
printf 'shaderPack=aqua_test\nenableShaders=false\n' > "$1/config/iris.properties"
