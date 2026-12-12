#version 150
uniform sampler2D InputTex;
uniform vec2 Direction;
in vec2 uv;
out vec4 fragColor;
vec3 source(vec2 st){
    vec4 s=texture(InputTex,st);
    if(Direction.y>0.)return s.rgb;
    float peak=max(s.r,max(s.g,s.b));
    return s.rgb*smoothstep(.54,1.0,peak)*s.a;
}
void main(){
    vec3 light=vec3(0.);
    for(int i=-6;i<=6;i++){
        float x=float(i);
        light+=source(uv+x*Direction)*(.137*exp(-x*x/16.));
    }
    fragColor=vec4(light,1.);
}
