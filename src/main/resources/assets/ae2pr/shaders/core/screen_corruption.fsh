#version 150

uniform sampler2D RegionMask;
uniform vec2 GuiSize;
uniform float Time;
uniform float Seed;

in vec2 texCoord;
out vec4 fragColor;

// 色板
const vec3 OUTER_EDGE = vec3(0.012, 0.014, 0.042);
const vec3 VOID_DARK = vec3(0.022, 0.028, 0.085);
const vec3 DEEP_BLUE = vec3(0.062, 0.098, 0.275);
const vec3 DEEP_PURPLE = vec3(0.155, 0.068, 0.305);
const vec3 CODE_BLUE = vec3(0.290, 0.460, 0.940);
const vec3 CODE_PURPLE = vec3(0.580, 0.360, 0.980);
const vec3 CHROMA_BLUE = vec3(0.240, 0.620, 1.000);
const vec3 CHROMA_PURPLE = vec3(0.800, 0.340, 1.000);
const vec3 EDGE_BLUE = vec3(0.420, 0.640, 1.000);
const vec3 EDGE_PURPLE = vec3(0.720, 0.460, 1.000);
const vec3 EDGE_BRIGHT = vec3(0.890, 0.880, 1.000);
const vec3 HEAL_BRIGHT = vec3(0.700, 0.860, 1.000);

// 3x5 像素十六进制字形 (0-9, A-F)，bit = x + y * 3，y 从上到下
const int GLYPHS[16] = int[16](
    31599, 29850, 29671, 31207,
    18925, 31183, 31695, 9511,
    31727, 31215, 23530, 15083,
    29263, 15211, 29391, 4815
);

float hash(vec2 value) {
    vec3 p = fract(vec3(value.xyx) * 0.1031);
    p += dot(p, p.yzx + 33.33 + Seed);
    return fract((p.x + p.y) * p.z);
}

vec2 maskSample(vec2 point) {
    vec2 uv = point / GuiSize;
    if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) {
        return vec2(0.0);
    }
    return texture(RegionMask, vec2(uv.x, 1.0 - uv.y)).rg;
}

float maskAt(vec2 point) {
    return maskSample(point).x;
}

vec3 maskGradOut(vec2 point) {
    float dx = maskAt(point + vec2(4.0, 0.0)) - maskAt(point - vec2(4.0, 0.0));
    float dy = maskAt(point + vec2(0.0, 4.0)) - maskAt(point - vec2(0.0, 4.0));
    vec2 grad = -vec2(dx, dy);
    float len = length(grad);
    vec2 dir = len > 0.0005 ? grad / len : vec2(0.0, -1.0);
    return vec3(dir, len * 0.125);
}

float boxSdf(vec2 p, vec2 halfSize) {
    vec2 q = abs(p) - halfSize;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0);
}

// 主裂口 + 边缘大块像素块平滑起伏的统一 SDF（负值内部，正值外部）
float bodySdf(vec2 point, float rawMask) {
    float baseD = (0.58 - rawMask) * 42.0;
    float d = baseD;
    if (rawMask > 0.06 && rawMask < 0.94) {
        vec2 baseCell = floor(point / 11.0);
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                vec2 cell = baseCell + vec2(float(dx), float(dy));
                vec2 cellCenter = (cell + 0.5) * 11.0;
                vec2 ms = maskSample(cellCenter);
                float m = ms.x;
                if (m < 0.44 || m > 0.72) {
                    continue;
                }
                float r0 = hash(cell + vec2(17.0, 43.0));
                if (r0 < 0.28) {
                    continue;
                }
                float r1 = hash(cell + vec2(61.0, 19.0));
                float cellRecover = clamp(1.0 - ms.y, 0.0, 1.0);
                vec3 grad = maskGradOut(cellCenter);
                float breathe = sin(Time * (1.1 + r1 * 1.1) + r0 * 6.2831);
                float inwardPull = smoothstep(0.0, 0.85, cellRecover) * 3.5;
                vec2 center = cellCenter + grad.xy * (breathe * 2.2 + (r1 - 0.48) * 2.0 - inwardPull);

                float centerMask = maskAt(center);
                float distToZero = (centerMask - 0.03) / max(grad.z, 0.002);
                float safeScale = smoothstep(5.0, 16.0, distToZero);
                float recoverShrink = 1.0 - smoothstep(0.15, 0.90, cellRecover);
                float halfSize = (mix(4.2, 6.0, r1) + breathe * 0.4) * safeScale * recoverShrink;
                if (halfSize < 0.5) {
                    continue;
                }
                d = min(d, boxSdf(point - center, vec2(halfSize)));
            }
        }
    }
    return d;
}

// 3x3 邻域平滑溢出像素碎块流：由内向外逐渐减小并在外缘直接湮灭，避免触及边界截断
void evalShardLayer(vec2 point, float gridSize, float minHalf, float maxHalf,
        float travel, float minMask, float maxMask, float annihilateMask, float density, float baseSpeed, vec2 salt,
        inout float minD, inout float bestAlpha, inout float bestLife, inout float bestAnnihilate) {
    vec2 baseCell = floor(point / gridSize);
    for (int dy = -1; dy <= 1; dy++) {
        for (int dx = -1; dx <= 1; dx++) {
            vec2 cell = baseCell + vec2(float(dx), float(dy));
            vec2 cellCenter = (cell + 0.5) * gridSize;
            vec2 ms = maskSample(cellCenter);
            float m = ms.x;
            if (m < minMask || m > maxMask) {
                continue;
            }
            float r0 = hash(cell + salt);
            float bandWeight = smoothstep(minMask, maxMask, m);
            if (r0 > density * (0.40 + bandWeight * 0.60)) {
                continue;
            }
            float r1 = hash(cell + salt + vec2(23.0, 53.0));
            float speed = baseSpeed * (0.68 + r1 * 0.64);
            float t = Time * speed + r0 * 13.0;
            float cycle = floor(t);
            float life = fract(t);

            float r2 = hash(cell + salt + vec2(cycle * 3.7, 71.0));
            if (r2 > 0.80) {
                continue;
            }

            float cellRecover = clamp(1.0 - ms.y, 0.0, 1.0);
            vec3 cellGrad = maskGradOut(cellCenter);
            vec2 dir = cellGrad.xy;
            vec2 perp = vec2(-dir.y, dir.x);

            // 先快后缓向外漂移，恢复阶段平滑回吸重组
            float ease = 1.0 - pow(1.0 - life, 2.5);
            float sway = sin(life * 5.2 + r2 * 6.2831) * 2.0 * (1.0 - cellRecover * 0.7);
            float pullIn = smoothstep(0.0, 0.85, cellRecover);
            float radialOffset = mix(-travel * 0.24 + ease * travel, -travel * 0.35, pullIn);
            vec2 center = cellCenter + dir * radialOffset + perp * (sway + (r2 - 0.4) * 3.6);

            float centerMask = maskAt(center);
            if (centerMask <= annihilateMask) {
                continue;
            }

            // 由内向外平滑递减，并结合到遮罩零边界的像素安全余量保证完整湮灭
            float radialScale = smoothstep(annihilateMask, 0.58, centerMask);
            vec3 centerGrad = maskGradOut(center);
            float distToZero = (centerMask - 0.03) / max(centerGrad.z, 0.002);
            float boundarySafety = smoothstep(4.5, 4.5 + maxHalf * 2.2, distToZero);

            float grow = smoothstep(0.0, 0.12, life);
            float lifeShrink = 1.0 - smoothstep(0.28, 0.94, life);
            float recoverShrink = 1.0 - smoothstep(0.18, 0.86, cellRecover);
            float sizeFactor = grow * pow(radialScale, 0.85) * lifeShrink * boundarySafety * recoverShrink;
            float halfSize = mix(minHalf, maxHalf, r1) * sizeFactor;
            if (halfSize < 0.45) {
                continue;
            }

            float d = boxSdf(point - center, vec2(halfSize));
            if (d < minD) {
                minD = d;
                bestAlpha = grow * smoothstep(0.45, 1.35, halfSize) * (1.0 - smoothstep(0.70, 0.95, cellRecover));
                bestLife = life;
                bestAnnihilate = 1.0 - smoothstep(0.18, 0.48, radialScale * lifeShrink);
            }
        }
    }
}

// 计算四位十六进制组在指定坐标的字形与故障参数
float sampleHexGlyph(vec2 p, float rowHeight, float groupWidth, float speedMul, vec2 salt,
        out float groupTint, out float glitchAmount, out float fadeAlpha, out float waveGlow) {
    groupTint = 0.0;
    glitchAmount = 0.0;
    fadeAlpha = 1.0;
    waveGlow = 0.0;

    float band = floor(p.y / rowHeight);
    float bandSeed = hash(vec2(band, salt.x));
    float bandSpeed = (10.0 + hash(vec2(band, salt.y)) * 16.0) * speedMul;
    float bandDir = bandSeed > 0.40 ? -1.0 : 1.0;
    float rowOffset = bandSeed * groupWidth;

    float flowedX = p.x + rowOffset + Time * bandSpeed * bandDir;
    float groupIdx = floor(flowedX / groupWidth);
    vec2 groupId = vec2(groupIdx, band);
    float groupHash = hash(groupId + salt);

    // 聚类疏密留白，避免排列过满
    vec2 clusterId = floor(vec2(flowedX / (groupWidth * 2.4), band / 2.4));
    float clusterDensity = hash(clusterId + salt + vec2(37.0, 19.0));
    if (groupHash < mix(0.30, 0.66, clusterDensity)) {
        return 0.0;
    }

    // 色差故障 -> 崩解消失 -> 重新写入的平滑周期
    float glitchSpeed = 0.22 + hash(groupId + vec2(11.0, 83.0)) * 0.28;
    float cyclePos = fract(Time * glitchSpeed + groupHash * 9.0);
    float cycleId = floor(Time * glitchSpeed + groupHash * 9.0);
    float willGlitch = step(0.58, hash(groupId + vec2(cycleId * 5.3, 41.0)));

    float glitchPeak = smoothstep(0.52, 0.66, cyclePos) * (1.0 - smoothstep(0.84, 0.94, cyclePos));
    glitchAmount = willGlitch * glitchPeak;
    float vanish = willGlitch * smoothstep(0.72, 0.88, cyclePos) * (1.0 - smoothstep(0.92, 1.0, cyclePos));
    float reappear = smoothstep(0.0, 0.12, cyclePos);
    fadeAlpha = (1.0 - vanish) * mix(1.0, reappear, willGlitch);
    if (fadeAlpha < 0.02) {
        return 0.0;
    }

    // 故障期加入平滑微小抖动
    float jitterX = glitchAmount * sin(Time * 42.0 + groupHash * 31.0) * 1.4;
    float localX = mod(flowedX + jitterX, groupWidth);
    float localY = mod(p.y, rowHeight);

    // 组级轻微上下错位，打破死板水平线
    float yShift = floor(hash(groupId + vec2(5.0, 29.0)) * max(1.0, rowHeight - 6.0));
    float glyphY = floor(localY - yShift);
    if (glyphY < 0.0 || glyphY >= 5.0) {
        return 0.0;
    }

    float charStep = 4.0;
    float slot = floor(localX / charStep);
    float pixelX = floor(mod(localX, charStep));
    if (slot >= 4.0 || pixelX >= 3.0) {
        return 0.0;
    }

    // 正常态缓慢跳变，色差故障期高频错乱跳变
    float refreshRate = mix(1.6, 14.0, glitchAmount);
    float epoch = floor(Time * refreshRate + groupHash * 17.0);
    float nibbleHash = hash(vec2(groupIdx * 4.0 + slot, band) + vec2(epoch * 3.0 + cycleId, floor(Seed)));
    int nibble = clamp(int(nibbleHash * 16.0), 0, 15);
    int bit = int(pixelX + glyphY * 3.0);

    groupTint = groupHash;
    float sweep = sin(p.x * 0.018 + p.y * 0.024 - Time * 2.1);
    waveGlow = pow(0.5 + 0.5 * sweep, 4.0);
    return float((GLYPHS[nibble] >> bit) & 1);
}

void main() {
    vec2 point = texCoord * GuiSize;
    vec2 ms = maskSample(point);
    float rawMask = ms.x;
    if (rawMask < 0.001) {
        discard;
    }
    float recover = clamp(1.0 - ms.y, 0.0, 1.0);

    float dBody = bodySdf(point, rawMask);
    float dShards = 100.0;
    float shardAlpha = 0.0;
    float shardLife = 0.0;
    float shardAnnihilate = 0.0;

    if (dBody > -2.0) {
        evalShardLayer(point, 24.0, 3.8, 5.6, 16.5, 0.24, 0.64, 0.16, 0.76, 0.42, vec2(101.0, 31.0),
                dShards, shardAlpha, shardLife, shardAnnihilate);
        evalShardLayer(point + vec2(11.0, 9.0), 17.0, 2.5, 3.8, 11.5, 0.18, 0.56, 0.12, 0.66, 0.58, vec2(211.0, 89.0),
                dShards, shardAlpha, shardLife, shardAnnihilate);
    }

    float d = min(dBody, dShards);
    if (d > 4.2) {
        discard;
    }

    // 恢复出场特效：由外向内的像素块重组消散与修复前沿高光
    float dissolve = 0.0;
    float healFrontier = 0.0;
    float healGrid = 0.0;
    float recoverFade = 1.0;
    if (recover > 0.001) {
        vec2 recCell = floor(point / 10.0);
        vec2 recLocal = fract(point / 10.0);
        float recNoise = hash(recCell + vec2(83.0, 149.0));
        float threshold = mix(0.04, 0.88, smoothstep(0.28, 0.95, rawMask)) + (recNoise - 0.5) * 0.22;
        dissolve = smoothstep(threshold - 0.09, threshold + 0.08, recover * 1.15);
        healFrontier = smoothstep(0.0, 0.45, dissolve) * (1.0 - smoothstep(0.45, 1.0, dissolve));
        healGrid = step(min(recLocal.x, recLocal.y), 0.12);
        recoverFade = (1.0 - dissolve) * (1.0 - smoothstep(0.84, 1.0, recover));
        if (recoverFade < 0.008 && healFrontier < 0.02) {
            discard;
        }
    }

    float shapeAlpha = mix(shardAlpha, 1.0, smoothstep(2.0, -1.0, dBody));
    float rimFlow = 0.5 + 0.5 * sin(point.x * 0.055 - point.y * 0.045 + Time * 2.8);
    float rimFlow2 = 0.5 + 0.5 * sin(point.x * 0.03 + point.y * 0.06 - Time * 1.9);
    vec3 rimTone = mix(EDGE_BLUE, EDGE_PURPLE, rimFlow);
    rimTone = mix(rimTone, HEAL_BRIGHT, recover * 0.55);

    // 外部区域
    if (d > 0.0) {
        float outerBorder = 1.0 - smoothstep(0.65, 1.25, d);
        float glowFade = smoothstep(4.2, 0.8, d);
        float glow = exp(-d * 0.85) * glowFade * (0.38 + 0.18 * rimFlow2 + recover * 0.35);
        vec3 glowColor = mix(EDGE_BLUE, EDGE_PURPLE, rimFlow);
        glowColor = mix(glowColor, HEAL_BRIGHT, recover * 0.65 + shardAnnihilate * 0.45);
        vec3 outColor = mix(glowColor, OUTER_EDGE, outerBorder * (1.0 - recover * 0.5));
        float outAlpha = max(outerBorder * recoverFade, glow * max(recoverFade, healFrontier * 0.7)) * shapeAlpha;
        if (outAlpha < 0.008) {
            discard;
        }
        fragColor = vec4(clamp(outColor, 0.0, 1.0), clamp(outAlpha, 0.0, 1.0));
        return;
    }

    // 内部底色
    vec2 tilted = vec2(point.x * 0.866 - point.y * 0.5, point.x * 0.5 + point.y * 0.866);
    vec2 facetCell = floor(tilted / 24.0);
    vec2 facetLocal = fract(tilted / 24.0);
    float facetTone = hash(facetCell + vec2(3.0, 79.0));
    float facetLine = smoothstep(0.06, 0.0, min(facetLocal.x, facetLocal.y));
    float diagSweep = pow(0.5 + 0.5 * sin(point.x * 0.016 + point.y * 0.022 - Time * 1.9), 5.0);

    float depthShade = smoothstep(0.32, 0.94, rawMask);
    vec3 baseTone = mix(DEEP_BLUE, DEEP_PURPLE, facetTone);
    vec3 color = mix(VOID_DARK, baseTone, 0.42 + (1.0 - depthShade) * 0.34);
    color += mix(CODE_BLUE, CODE_PURPLE, facetTone) * facetLine * (0.07 + diagSweep * 0.14 + recover * 0.25);

    if (dBody <= dShards + 0.5) {
        // 深层暗淡视差字节码，增加空间纵深感
        float bgTint, bgGlitch, bgFade, bgWave;
        float bgGlyph = sampleHexGlyph(point * 1.25 + vec2(37.0, 19.0), 11.0, 26.0, 0.48, vec2(151.0, 67.0),
                bgTint, bgGlitch, bgFade, bgWave);
        color += mix(DEEP_BLUE, CODE_PURPLE, bgTint) * bgGlyph * bgFade * 0.32 * (1.0 - recover * 0.7);

        // 主层错乱字节码 + 色差错误 -> 崩解消失特效
        float fgTint, fgGlitch, fgFade, fgWave;
        float fgGlyph = sampleHexGlyph(point, 10.0, 24.0, 1.0, vec2(43.0, 17.0),
                fgTint, fgGlitch, fgFade, fgWave);

        vec3 codeTone = mix(CODE_BLUE, CODE_PURPLE, smoothstep(0.22, 0.78, fgTint));
        codeTone = mix(codeTone, EDGE_BRIGHT, fgWave * 0.48 + fgGlitch * 0.35 + recover * 0.45);
        float codeVisibility = 1.0 - smoothstep(0.35, 0.85, recover);
        color = mix(color, codeTone, fgGlyph * fgFade * (0.62 + fgWave * 0.32) * codeVisibility);

        // 触发色差错误时，左右分离出电光蓝与霓虹紫双通道残影
        float sep = 1.6 + fgGlitch * 2.4;
        float rTint, rGlitch, rFade, rWave;
        float bGlyph = sampleHexGlyph(point + vec2(sep, 0.0), 10.0, 24.0, 1.0, vec2(43.0, 17.0),
                rTint, rGlitch, rFade, rWave);
        float pTint, pGlitch, pFade, pWave;
        float pGlyph = sampleHexGlyph(point - vec2(sep, 0.0), 10.0, 24.0, 1.0, vec2(43.0, 17.0),
                pTint, pGlitch, pFade, pWave);
        color += CHROMA_BLUE * bGlyph * rGlitch * rFade * 0.78 * codeVisibility;
        color += CHROMA_PURPLE * pGlyph * pGlitch * pFade * 0.78 * codeVisibility;

        // 能量扫描波泛光
        color += mix(CODE_BLUE, EDGE_PURPLE, rimFlow2) * diagSweep * 0.09;
    } else {
        // 独立溢出像素碎块核心：接近外缘湮灭时短暂闪亮后消散
        float shardGlow = (1.0 - shardLife) * 0.45 + shardAnnihilate * 0.65;
        vec3 shardCore = mix(DEEP_BLUE, DEEP_PURPLE, rimFlow);
        color = mix(shardCore * 1.25, mix(rimTone, EDGE_BRIGHT, shardAnnihilate * 0.6), clamp(shardGlow, 0.0, 1.0));
    }

    // 内侧柔和蓝紫辉光与流动内包边
    float innerGlow = exp(d * 0.30) * (0.26 + recover * 0.42);
    color += rimTone * innerGlow * (0.75 + 0.35 * rimFlow2);

    float innerBorder = 1.0 - smoothstep(0.75, 1.45, -d);
    vec3 borderCol = mix(rimTone, EDGE_BRIGHT, 0.28 + 0.32 * rimFlow + recover * 0.35);
    color = mix(color, borderCol, innerBorder);

    // 恢复前沿像素重组闪光
    if (recover > 0.001) {
        vec3 healCol = mix(EDGE_BLUE, HEAL_BRIGHT, 0.5 + 0.5 * healGrid);
        color = mix(color, healCol, clamp(healFrontier * 1.45, 0.0, 1.0));
        color += HEAL_BRIGHT * recover * (1.0 - recover) * 0.35;
    }

    // 紧贴 0 边界处的极细外深边过渡
    float edgeBlend = smoothstep(-0.35, 0.0, d);
    color = mix(color, OUTER_EDGE, edgeBlend * 0.65 * (1.0 - recover * 0.6));

    float finalAlpha = max(recoverFade, healFrontier * 0.92) * shapeAlpha;
    if (finalAlpha < 0.008) {
        discard;
    }
    fragColor = vec4(clamp(color, 0.0, 1.0), clamp(finalAlpha, 0.0, 1.0));
}
