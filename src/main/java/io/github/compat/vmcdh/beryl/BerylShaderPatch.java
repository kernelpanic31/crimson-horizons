/*
 * Decompiled with CFR 0.152.
 */
package io.github.compat.vmcdh.beryl;

import io.github.compat.vmcdh.beryl.BerylIntegration;

public final class BerylShaderPatch {
    private static final String MAIN = "void main()";
    private static final String VERT_DECLS = "out vec4 vmcdhAlbedo;\nout vec2 vmcdhLight;\nflat out uint vmcdhMaterial;\n\n";
    private static final String VERT_BODY = "vmcdhAlbedo = uIsWhiteWorld ? vec4(1.0) : vColor;\n    // (block, sky). DH packs sky | block << 4; its own skyLight/blockLight names are swapped.\n    vmcdhLight = vec2(float(lights / 16u), float(lights & 15u));\n    vmcdhMaterial = irisMaterial;\n";
    private static final String FRAG_DECLS = "in vec4 vmcdhAlbedo;\nin vec2 vmcdhLight;\nflat in uint vmcdhMaterial;\nuniform vec3 VmcdhLightColor;\nuniform vec3 VmcdhAmbientLight;\nuniform vec4 VmcdhSkyColor;\nuniform vec3 VmcdhLightDirWS;\nuniform vec4 VmcdhLightParams;\nuniform vec4 VmcdhAmbientParams;\nuniform vec4 FogColor;\n\nvec3 vmcdhNormal(uint index)\n{\n    switch (index)\n    {\n        case 0u: return vec3(0.0, -1.0, 0.0);\n        case 1u: return vec3(0.0, 1.0, 0.0);\n        case 2u: return vec3(0.0, 0.0, -1.0);\n        case 3u: return vec3(0.0, 0.0, 1.0);\n        case 4u: return vec3(-1.0, 0.0, 0.0);\n        default: return vec3(1.0, 0.0, 0.0);\n    }\n}\n\n// EDhApiBlockMaterial.WATER.index\nconst uint VMCDH_WATER = 12u;\n\n// Beryl's getSkyColor (lighting.glsl); withSun adds its sun-direction Mie glow.\nvec3 vmcdhSkyColor(float RdotL, float RdotUp, float SoUp, bool withSun)\n{\n    float lightVisibility = VmcdhLightParams.y;\n    float nightFactor = VmcdhLightParams.z;\n    float f1 = 1.0 - 0.25 / (40.0 * RdotUp * RdotUp + 0.25);\n    vec3 color = mix(FogColor.rgb, VmcdhSkyColor.rgb, f1);\n    float m1 = (1.0 - SoUp) * 1.15;\n    m1 = min(m1 * m1, 1.0);\n    m1 = m1 * m1;\n    float m2 = (1.0 - RdotUp) * 1.15;\n    m2 = min(m2, 1.0);\n    m2 = m2 * m2 * m1 * min(RdotL * 0.9 + 0.1, 1.0) * lightVisibility * (1.0 - nightFactor);\n    color = mix(color, vec3(0.75, 0.27, 0.15), m2);\n    if (withSun)\n    {\n        float f = 10.0 + 200.0 * lightVisibility;\n        color += VmcdhLightColor * 0.2 * min(1.0 / ((1.0 - RdotL) * f + 1.0), 1.0);\n    }\n    return color;\n}\n\nvoid vmcdhApplyBeryl(inout vec4 color)\n{\n    if (VmcdhAmbientParams.z < 0.5)\n    {\n        return;\n    }\n    vec3 up = vec3(0.0, 1.0, 0.0);\n    vec3 L = normalize(VmcdhLightDirWS);\n    vec3 N = vmcdhNormal(vNormalIndex);\n\n    // DH's color is lightmap * albedo (and tile/noise); divide the lightmap back out.\n    vec3 albedo = color.rgb / max(vertexColor.rgb, vec3(1.0 / 255.0)) * vmcdhAlbedo.rgb;\n    albedo = pow(clamp(albedo, 0.0, 1.0), vec3(2.2));\n\n    // Beryl's light terms (terrain.vsh), from 0-15 light levels\n    float lightY = vmcdhLight.y / 16.0;\n    lightY *= lightY;\n    float lightZ = max((lightY - 0.5) / 0.5, 0.0);\n    float lightYM = max(lightY * VmcdhAmbientParams.x - VmcdhLightParams.z, VmcdhAmbientParams.y);\n    float lightX = vmcdhLight.x / 16.0;\n    lightX = lightX * lightX * (1.0 - lightYM) * 2.0;\n\n    float dist = length(vertexWorldPos);\n    vec3 dir = vertexWorldPos / max(dist, 0.0001);\n    float SoUp = max(dot(up, L), 0.0);\n\n    vec3 lit;\n    if (vmcdhMaterial == VMCDH_WATER && vNormalIndex == 1u)\n    {\n        // Beryl's water.glsl without SSR: Fresnel-weighted sky reflection plus a sun glint.\n        vec3 V = -dir;\n        vec3 R = reflect(dir, N);\n        vec3 sky = vmcdhSkyColor(max(dot(R, L), 0.0), max(dot(R, up), 0.0), SoUp, true);\n        float NdotV = max(dot(N, V), 0.0);\n        float fresnel = 0.04 + 0.96 * pow(1.0 - NdotV, 5.0);\n        vec3 reflection = fresnel * sky + (1.0 - fresnel) * albedo * 0.1 * 0.31830988618 * sky;\n\n        vec3 H = normalize(V + L);\n        float NdotH = max(dot(N, H), 0.0);\n        float glintFresnel = 0.04 + 0.96 * pow(1.0 - max(dot(H, V), 0.0), 5.0);\n        vec3 sunRadiance = VmcdhLightColor * 0.6 * VmcdhLightParams.y;\n        vec3 glint = max(dot(N, L), 0.0) * NdotV * glintFresnel / (1.01 - NdotH * NdotH)\n                * sunRadiance * 0.2 * length(albedo);\n\n        lit = (reflection + glint) * lightZ + albedo * 0.3 * (lightYM + lightX * vec3(1.0, 0.7, 0.5));\n        color.a = min((1.0 - NdotV) * 0.8 + vmcdhAlbedo.a * 0.3, 1.0);\n    }\n    else\n    {\n        vec3 radiance = VmcdhLightColor * 0.6 * clamp((dot(up, L) - 0.04) * 50.0, 0.0, 1.0);\n        vec3 sun = albedo * 0.31830988618 * radiance * max(dot(N, L), 0.0);\n        lit = sun * lightZ + albedo * (lightYM * VmcdhAmbientLight + lightX * vec3(1.0, 0.7, 0.5));\n        lit += radiance * 0.1 * max(dot(N, up), 0.0) * albedo * lightZ;\n    }\n\n    // Beryl's atmospheric fog (fog2.glsl), without the sun-direction in-scatter\n    vec3 fogColor = vmcdhSkyColor(max(dot(dir, L), 0.0), max(dot(dir, up), 0.0), SoUp, false);\n    lit = mix(lit, fogColor, 1.0 - exp(-dist * VmcdhLightParams.w));\n\n    color.rgb = pow(clamp(lit / VmcdhAmbientParams.w, 0.0, 1.0), vec3(1.0 / 2.2));\n}\n\n";
    private static final String GENERIC_VERT_DECLS = "out vec4 vmcdhBaseColor;\nout vec3 vmcdhWorldPos;\nflat out uint vmcdhFace;\nflat out uint vmcdhMaterial;\n\n";
    private static final String GENERIC_VERT_BODY = "    vmcdhBaseColor = aColor;\n    vmcdhWorldPos = trans + vPosition;\n    vmcdhFace = uint(vertexIndex / 4);\n    vmcdhMaterial = aMaterial;\n";
    private static final String GENERIC_FRAG_DECLS = "in vec4 vmcdhBaseColor;\nin vec3 vmcdhWorldPos;\nflat in uint vmcdhFace;\nflat in uint vmcdhMaterial;\nuniform vec3 VmcdhLightColor;\nuniform vec4 VmcdhSkyColor;\nuniform vec3 VmcdhLightDirWS;\nuniform vec4 VmcdhLightParams;\nuniform vec4 VmcdhAmbientParams;\nuniform vec4 FogColor;\n\n// EDhApiBlockMaterial.ILLUMINATED.index (beacon beams)\nconst uint VMCDH_ILLUMINATED = 15u;\n\nvec3 vmcdhFaceNormal(uint face)\n{\n    switch (face)\n    {\n        case 0u: return vec3(0.0, 0.0, -1.0);\n        case 1u: return vec3(0.0, 0.0, 1.0);\n        case 2u: return vec3(-1.0, 0.0, 0.0);\n        case 3u: return vec3(1.0, 0.0, 0.0);\n        case 4u: return vec3(0.0, -1.0, 0.0);\n        default: return vec3(0.0, 1.0, 0.0);\n    }\n}\n\n// Beryl's getSkyColor without its sun glow (see the terrain patch)\nvec3 vmcdhFogSky(float RdotL, float RdotUp, float SoUp)\n{\n    float f1 = 1.0 - 0.25 / (40.0 * RdotUp * RdotUp + 0.25);\n    vec3 color = mix(FogColor.rgb, VmcdhSkyColor.rgb, f1);\n    float m1 = (1.0 - SoUp) * 1.15;\n    m1 = min(m1 * m1, 1.0);\n    m1 = m1 * m1;\n    float m2 = (1.0 - RdotUp) * 1.15;\n    m2 = min(m2, 1.0);\n    m2 = m2 * m2 * m1 * min(RdotL * 0.9 + 0.1, 1.0) * VmcdhLightParams.y * (1.0 - VmcdhLightParams.z);\n    return mix(color, vec3(0.75, 0.27, 0.15), m2);\n}\n\nvoid vmcdhApplyBerylGeneric(inout vec4 color)\n{\n    if (VmcdhAmbientParams.z < 0.5)\n    {\n        return;\n    }\n    vec3 up = vec3(0.0, 1.0, 0.0);\n    vec3 L = normalize(VmcdhLightDirWS);\n    vec3 base = pow(clamp(vmcdhBaseColor.rgb, 0.0, 1.0), vec3(2.2));\n    float dist = length(vmcdhWorldPos);\n    vec3 dir = vmcdhWorldPos / max(dist, 0.0001);\n\n    vec3 lit;\n    if (vmcdhMaterial == VMCDH_ILLUMINATED)\n    {\n        lit = base * 2.0;\n    }\n    else\n    {\n        // Beryl's clouds.fsh, tinted by the cloud color (its ColorModulator)\n        vec3 N = vmcdhFaceNormal(vmcdhFace);\n        vec3 H = normalize(-dir + L);\n        float NdotDown = max(dot(-up, N), 0.0);\n        vec3 mie = VmcdhLightColor * min(1.0 / ((1.0 - max(dot(dir, L), 0.0)) * 20.0 + 1.0), 0.8);\n        lit = vec3(max(dot(N, H), 0.0) * 0.4 + 0.1) * VmcdhLightColor;\n        lit += (0.1 + 0.2 * (1.0 - NdotDown)) * mie;\n        lit *= base;\n\n        vec3 fogColor = vmcdhFogSky(max(dot(dir, L), 0.0), max(dot(dir, up), 0.0), max(dot(up, L), 0.0));\n        lit = mix(lit, fogColor, 1.0 - exp(-dist * VmcdhLightParams.w));\n    }\n    color.rgb = pow(clamp(lit / VmcdhAmbientParams.w, 0.0, 1.0), vec3(1.0 / 2.2));\n}\n\n";

    private BerylShaderPatch() {
    }

    public static String patchGeneric(String src) {
        int main = src.indexOf(MAIN);
        int end = src.lastIndexOf(125);
        if (main < 0 || end < main) {
            return BerylShaderPatch.warn("generic object", src);
        }
        if (src.contains("uNorthShading")) {
            return src.substring(0, main) + GENERIC_VERT_DECLS + src.substring(main, end) + GENERIC_VERT_BODY + src.substring(end);
        }
        return src.substring(0, main) + GENERIC_FRAG_DECLS + src.substring(main, end) + "    vmcdhApplyBerylGeneric(fragColor);\n" + src.substring(end);
    }

    public static String patch(String src) {
        if (src.contains("irisNormal") && src.contains("uCombinedMatrix")) {
            return BerylShaderPatch.patchVertex(src);
        }
        if (src.contains("uBlockAtlas") && src.contains("vNormalIndex")) {
            return BerylShaderPatch.patchFragment(src);
        }
        return src;
    }

    private static String patchVertex(String src) {
        int main = src.indexOf(MAIN);
        int position = src.indexOf("gl_Position = uCombinedMatrix");
        if (main < 0 || position < main) {
            return BerylShaderPatch.warn("terrain vertex", src);
        }
        return src.substring(0, main) + VERT_DECLS + src.substring(main, position) + VERT_BODY + src.substring(position);
    }

    private static String patchFragment(String src) {
        int main = src.indexOf(MAIN);
        int end = src.lastIndexOf(125);
        if (main < 0 || end < main) {
            return BerylShaderPatch.warn("terrain fragment", src);
        }
        return src.substring(0, main) + FRAG_DECLS + src.substring(main, end) + "    vmcdhApplyBeryl(fragColor);\n" + src.substring(end);
    }

    private static String warn(String what, String src) {
        BerylIntegration.LOGGER.warn("DH {} shader didn't match the expected layout; LODs keep DH's lighting under Beryl", (Object)what);
        return src;
    }
}

