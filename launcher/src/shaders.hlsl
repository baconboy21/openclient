// The character: a skin on boxes, lit by the scene behind it.
cbuffer C : register(b0) { float4 view; float4 key; float4 rim; float4 amb; };   // view: scale x, scale y, distance, y offset
struct V { float3 p : P; float3 n : N; float2 t : T; float k : K; }; struct O { float4 h : SV_Position; float3 n : N; float2 t : T; float k : K; };
Texture2D skin : register(t0); Texture2D cape : register(t1); SamplerState near_ : register(s0); SamplerState soft : register(s1);
O vs(V v) { O o; float w = 1 - v.p.z / view.z; o.h = float4(v.p.x * view.x, (v.p.y + view.w) * view.y, (.5 - v.p.z / 200) * w, w); o.n = v.n; o.t = v.t; o.k = v.k; return o; }
float4 ps(O i, bool front : SV_IsFrontFace) : SV_Target {
    float4 c = i.k > .5 ? cape.Sample(soft, i.t) : skin.Sample(near_, i.t); clip(c.a - .1); float3 n = normalize(i.n);
    float a = saturate(dot(n, normalize(float3(-.45, .55, .75)))), l = saturate(dot(n, normalize(float3(-.95, .15, -.25)))), r = saturate(dot(n, normalize(float3(.95, .25, -.25)))), t = saturate(dot(n, normalize(float3(0, 1, -.35))));
    float3 light = amb.rgb + key.rgb * a + rim.rgb * (l * .8 + r + t * .7); if (i.k > 1.5) light *= .6; return float4(pow(saturate(pow(c.rgb, 2.2) * light), 1 / 2.2), 1);
}
