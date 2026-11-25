package com.surya.meowsic.ui.glass

import org.intellij.lang.annotations.Language

@Language("AGSL")
private const val ROUNDED_RECT_SDF = """
float radiusAt(float2 coord, float4 radii) {
    if (coord.x >= 0.0) {
        if (coord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (coord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float sdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    float outside = length(max(cornerCoord, 0.0)) - radius;
    float inside = min(max(cornerCoord.x, cornerCoord.y), 0.0);
    return outside + inside;
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x >= 0.0 || cornerCoord.y >= 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0001));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}
"""

/**
 * Pure AGSL optical lens refraction shader with 7-band chromatic dispersion around curved glass edges.
 */
@Language("AGSL")
const val MEOWSIC_LIQUID_GLASS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float4 cornerRadii;
uniform float refractionHeight;
uniform float refractionAmount;
uniform float depthEffect;
uniform float chromaticAberration;

$ROUNDED_RECT_SDF

float circleMap(float x) {
    return 1.0 - sqrt(max(0.0, 1.0 - x * x));
}

half4 main(float2 coord) {
    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 centered = coord - halfSize;
    float maxR = min(halfSize.x, halfSize.y);
    float radius = min(radiusAt(centered, cornerRadii), maxR);

    float sd = sdRoundedRect(centered, halfSize, radius);
    if (refractionHeight <= 0.5 || -sd >= refractionHeight) {
        return content.eval(coord);
    }

    float clampedSd = min(sd, 0.0);
    float normDepth = clamp(1.0 - (-clampedSd / refractionHeight), 0.0, 1.0);
    float d = circleMap(normDepth) * refractionAmount;

    float gradRadius = min(radius * 1.5, maxR);
    float2 dir = length(centered) > 0.001 ? normalize(centered) : float2(0.0, 1.0);
    float2 grad = normalize(gradSdRoundedRect(centered, halfSize, gradRadius) + depthEffect * dir);

    float2 refracted = coord + d * grad;

    if (chromaticAberration <= 0.001) {
        return content.eval(refracted);
    }

    float dispStrength = chromaticAberration * ((centered.x * centered.y) / max(halfSize.x * halfSize.y, 1.0));
    float2 disp = d * grad * dispStrength;

    half4 color = half4(0.0);
    half4 r = content.eval(refracted + disp);
    color.r += r.r / 3.5; color.a += r.a / 7.0;

    half4 o = content.eval(refracted + disp * (2.0 / 3.0));
    color.r += o.r / 3.5; color.g += o.g / 7.0; color.a += o.a / 7.0;

    half4 y = content.eval(refracted + disp * (1.0 / 3.0));
    color.r += y.r / 3.5; color.g += y.g / 3.5; color.a += y.a / 7.0;

    half4 g = content.eval(refracted);
    color.g += g.g / 3.5; color.a += g.a / 7.0;

    half4 c = content.eval(refracted - disp * (1.0 / 3.0));
    color.g += c.g / 3.5; color.b += c.b / 3.0; color.a += c.a / 7.0;

    half4 b = content.eval(refracted - disp * (2.0 / 3.0));
    color.b += b.b / 3.0; color.a += b.a / 7.0;

    half4 p = content.eval(refracted - disp);
    color.r += p.r / 7.0; color.b += p.b / 3.0; color.a += p.a / 7.0;

    return color;
}
"""
