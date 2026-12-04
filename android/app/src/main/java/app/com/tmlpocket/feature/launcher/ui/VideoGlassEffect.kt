package app.com.tmlpocket.feature.launcher.ui

import android.annotation.TargetApi
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import androidx.compose.ui.geometry.Rect

@TargetApi(33)
internal class VideoGlassEffect {
    private companion object {
        const val MAX_REGIONS = 32
    }

    private val shader =
        RuntimeShader(
            """
        uniform shader frame;
        uniform float4 rects[$MAX_REGIONS];
        uniform float4 clips[$MAX_REGIONS];
        uniform float4 radiiX[$MAX_REGIONS];
        uniform float4 radiiY[$MAX_REGIONS];
        uniform float2 size;
        uniform int count;
        uniform float blur;
        uniform float blurFactors[$MAX_REGIONS];
        uniform float popupExtraBlur;
        uniform float scrollFeather;
        uniform int popupCount;
        uniform float bend;
        uniform float dispersion;
        uniform float density;
        uniform float highlight;
        uniform float staticScene;
        uniform float2 pointer;

        half4 sampleFrame(float2 p) { return frame.eval(clamp(p, float2(.5), size - .5)); }
        half4 main(float2 p) {
            half4 original = sampleFrame(p);
            for (int i = 0; i < $MAX_REGIONS; ++i) {
                if (i >= count) break;
                float4 box = rects[i];
                float4 clip = clips[i];
                float2 lo = max(box.xy, clip.xy), hi = min(box.zw, clip.zw);
                if (p.x < lo.x || p.y < lo.y || p.x >= hi.x || p.y >= hi.y) continue;
                // Distances to the four actual edges. Clip edges never produce refraction.
                float4 inset = float4(p - box.xy, box.zw - p);
                float2 nearEdge = min(inset.xy, inset.zw);
                float2 side = sign(inset.xy - inset.zw);
                float depth = min(nearEdge.x, nearEdge.y);
                float2 normal = nearEdge.x < nearEdge.y ? float2(side.x,0.) : float2(0.,side.y);
                float4 rx = radiiX[i], ry = radiiY[i];
                float2 dist = float2(0.), radius = float2(0.), quadrant = float2(0.);
                if (inset.x < rx.x && inset.y < ry.x) {
                    dist = inset.xy; radius = float2(rx.x,ry.x); quadrant = float2(-1.,-1.);
                } else if (inset.z < rx.y && inset.y < ry.y) {
                    dist = inset.zy; radius = float2(rx.y,ry.y); quadrant = float2(1.,-1.);
                } else if (inset.z < rx.z && inset.w < ry.z) {
                    dist = inset.zw; radius = float2(rx.z,ry.z); quadrant = float2(1.,1.);
                } else if (inset.x < rx.w && inset.w < ry.w) {
                    dist = inset.xw; radius = float2(rx.w,ry.w); quadrant = float2(-1.,1.);
                }
                if (radius.x > 0.) {
                    float2 v = (radius - dist) / radius;
                    float len = max(length(v), .0001);
                    float2 gradient = v / (len * radius);
                    depth = (1. - len) / max(length(gradient), .0001);
                    normal = quadrant * normalize(gradient);
                }
                if (depth <= 0.) continue;
                float band = max(1., min(2. + bend, min(box.z-box.x,box.w-box.y)*.32));
                float edge = 1. - smoothstep(0., band, depth);
                float2 center = p - normal * min(bend, band) * edge;
                if (staticScene > .5) {
                    float2 halfBox=(box.zw-box.xy)*.5;
                    float2 face=(p-(box.xy+halfBox))/max(halfBox,float2(1.));
                    float bevel=min(min(halfBox.x,halfBox.y)*.48,19.*density);
                    edge=clamp(1.-depth/max(1.,bevel),0.,1.);
                    float amount=bend/max(.001,12.*density);
                    float2 xy=normal*pow(edge,1.65)*.94+clamp(face,-1.,1.)*.045*(1.-edge);
                    float3 ray=refract(float3(0.,0.,-1.),float3(xy,sqrt(max(.001,1.-dot(xy,xy)))),1./1.45);
                    center=p+ray.xy/max(-ray.z,.05)*(18.+amount*57.)*density*amount-face*halfBox*.016*amount;
                }
                half4 base = sampleFrame(center);
                half4 color = base;
                float regionBlur = blur * blurFactors[i] + (i < popupCount ? popupExtraBlur : 0.);
                if (regionBlur > .01) {
                    float2 a = float2(regionBlur, 0.), b = a.yx;
                    color = base*.25 + (sampleFrame(center+a)+sampleFrame(center-a)+sampleFrame(center+b)+sampleFrame(center-b))*.125;
                    a = float2(regionBlur,regionBlur)*.68; b = float2(a.x,-a.y);
                    color += (sampleFrame(center+a)+sampleFrame(center-a)+sampleFrame(center+b)+sampleFrame(center-b))*.0625;
                }
                if (dispersion * edge > .01) {
                    float2 split = normal * edge * dispersion;
                    color.r += (sampleFrame(center+split).r-base.r)*.5;
                    color.b += (sampleFrame(center-split).b-base.b)*.5;
                }
                if (staticScene > .5) {
                    float2 light=normalize(pointer-(box.xy+box.zw)*.5+float2(-80.,-150.)*density);
                    float directional=pow(max(0.,dot(normal,light)),7.);
                    float opposite=pow(max(0.,dot(normal,-light)),7.)*.52;
                    float outline=1.-smoothstep(.12*density,1.1*density,abs(depth-.65*density));
                    color.rgb += half3(highlight*((directional+opposite)*pow(edge,4.)*.065+outline*(.018+directional*.35+opposite*.15)));
                    color.rgb += half3(highlight*exp(-length((p-pointer)/float2(180.,150.)/density)*2.)*.0096);
                }
                // Fade only edges cut by a scrolling ancestor; preserve real rounded borders.
                float reveal = 1.;
                if (clip.y > box.y + .5) reveal *= smoothstep(0., scrollFeather, p.y - clip.y);
                if (clip.w < box.w - .5) reveal *= smoothstep(0., scrollFeather, clip.w - p.y);
                return mix(original, color, reveal * smoothstep(0., 1., depth));
            }
            return original;
        }
    """
                .trimIndent()
        )

    private val rects = FloatArray(MAX_REGIONS * 4)
    private val clips = FloatArray(MAX_REGIONS * 4)
    private val radiiX = FloatArray(MAX_REGIONS * 4)
    private val radiiY = FloatArray(MAX_REGIONS * 4)
    private val blurFactors = FloatArray(MAX_REGIONS)

    fun configure(
        settings: GlassFrame,
        width: Int,
        height: Int,
        density: Float,
        staticScene: Boolean = false,
    ): RenderEffect {
        val stage = settings.viewport
        val sx = width / stage.width.coerceAtLeast(1f)
        val sy = height / stage.height.coerceAtLeast(1f)
        fun write(array: FloatArray, offset: Int, r: Rect) {
            array[offset] = (r.left - stage.left) * sx
            array[offset + 1] = (r.top - stage.top) * sy
            array[offset + 2] = (r.right - stage.left) * sx
            array[offset + 3] = (r.bottom - stage.top) * sy
        }
        val count = minOf(settings.regions.size, MAX_REGIONS)
        var popupCount = 0
        for (i in 0 until count) {
            val region = settings.regions[i]
            val offset = i * 4
            write(rects, offset, region.box)
            write(clips, offset, region.clip)
            val radius = minOf(region.radius, region.box.width / 2, region.box.height / 2)
            radiiX.fill(radius * sx, offset, offset + 4)
            radiiY.fill(radius * sy, offset, offset + 4)
            blurFactors[i] = region.role.blurFactor
            if (region.role == GlassRole.Popup) popupCount++
        }
        shader.setFloatUniform("blurFactors", blurFactors)
        shader.setFloatUniform("rects", rects)
        shader.setFloatUniform("clips", clips)
        shader.setFloatUniform("radiiX", radiiX)
        shader.setFloatUniform("radiiY", radiiY)
        shader.setFloatUniform("size", width.toFloat(), height.toFloat())
        val pointer = settings.pointer
        shader.setFloatUniform(
            "pointer",
            pointer?.let { (it.x - stage.left) * sx } ?: width * .25f,
            pointer?.let { (it.y - stage.top) * sy } ?: height * .15f,
        )
        shader.setIntUniform("count", count)
        shader.setIntUniform("popupCount", popupCount)
        shader.setFloatUniform("scrollFeather", maxOf(1f, 12f * density))
        shader.setFloatUniform("density", density)
        shader.setFloatUniform("staticScene", if (staticScene) 1f else 0f)
        shader.setFloatUniform("highlight", settings.highlight.coerceIn(0, 100) / 65f)
        shader.setFloatUniform("popupExtraBlur", 12f * density)
        shader.setFloatUniform("blur", settings.blur.coerceIn(0, 32) * density * .35f)
        shader.setFloatUniform("bend", settings.refraction.coerceIn(0, 100) * density * .12f)
        shader.setFloatUniform("dispersion", settings.dispersion.coerceIn(0, 100) * density * .025f)
        return RenderEffect.createRuntimeShaderEffect(shader, "frame")
    }
}
