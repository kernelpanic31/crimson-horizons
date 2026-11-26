package io.github.compat.vmcdh.shader;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class DhShaderFixer {
    private static final Pattern COMMENT = Pattern.compile("//[^\\n]*|/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern IO_LOCATION = Pattern.compile(
            "layout\\s*\\(\\s*location\\s*=\\s*\\d+\\s*\\)\\s*(?=((flat|smooth|noperspective|centroid)\\s+)?(in|out)\\b)");
    private static final Pattern FRAG_COORD = Pattern.compile("(?m)^\\s*in\\s+vec4\\s+gl_FragCoord\\s*;");
    private static final Pattern CONST_IN = Pattern.compile("\\bconst\\s+in\\s+");
    private static final Pattern QUAD_TEX_COORD = Pattern.compile(
            "texCoord\\s*=\\s*vPosition\\.xy\\s*\\*\\s*0\\.5\\s*\\+\\s*0\\.5\\s*;");
    private static final Pattern NDC_FROM_TEX_COORD = Pattern.compile(
            "vec4\\(\\s*texCoord\\.xy\\s*,\\s*fragmentDepth\\s*,");
    private static final Pattern SSAO_SAMPLE_LOOKUP = Pattern.compile(
            "textureLod\\(\\s*uDhDepthTexture\\s*,\\s*sampleClipPos\\.xy\\s*,");
    private static final Pattern SSAO_VIEW_NORMAL = Pattern.compile(
            "cross\\(\\s*dFdx\\(\\s*viewPos\\.xyz\\s*\\)\\s*,\\s*dFdy\\(\\s*viewPos\\.xyz\\s*\\)\\s*\\)");
    private static final Pattern NDC_TO_TEX_COORD = Pattern.compile(
            "\\(\\s*previousPosition\\.xy\\s*/\\s*previousPosition\\.w\\s*\\)\\s*\\*\\s*0\\.5\\s*\\+\\s*0\\.5");

    private DhShaderFixer() {
    }

    public static String fix(String src) {
        Matcher m = COMMENT.matcher(src);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String newlines = m.group().replaceAll("[^\\n]", "");
            m.appendReplacement(sb, newlines.isEmpty() ? " " : newlines);
        }
        m.appendTail(sb);
        String s = IO_LOCATION.matcher(sb).replaceAll("");
        s = FRAG_COORD.matcher(s).replaceAll("");
        s = CONST_IN.matcher(s).replaceAll("const ");
        s = QUAD_TEX_COORD.matcher(s).replaceAll(
                "texCoord = vec2(vPosition.x * 0.5 + 0.5, 0.5 - vPosition.y * 0.5);");
        s = NDC_FROM_TEX_COORD.matcher(s).replaceAll(
                "vec4(texCoord.x, 1.0 - texCoord.y, fragmentDepth,");
        s = SSAO_SAMPLE_LOOKUP.matcher(s).replaceAll(
                "textureLod(uDhDepthTexture, vec2(sampleClipPos.x, 1.0 - sampleClipPos.y),");
        s = SSAO_VIEW_NORMAL.matcher(s).replaceAll(
                "cross(dFdy(viewPos.xyz), dFdx(viewPos.xyz))");
        return NDC_TO_TEX_COORD.matcher(s).replaceAll(
                "(previousPosition.xy / previousPosition.w) * vec2(0.5, -0.5) + 0.5");
    }
}
