(function () {
    if (document.getElementById('nnAmbientStage')) return;
    var body = document.body;
    if (!body || !body.classList.contains('storefront-body')) return;

    var prefersReduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;

    var stage = document.createElement('div');
    stage.id = 'nnAmbientStage';
    stage.className = 'nn-ambient-stage';
    stage.setAttribute('aria-hidden', 'true');
    stage.innerHTML = '<canvas id="nnShaderCanvas"></canvas><div class="nn-ambient-sheen"></div><canvas id="nnBokehCanvas"></canvas>';
    body.insertBefore(stage, body.firstChild);

    var shaderCanvas = document.getElementById('nnShaderCanvas');
    var bokehCanvas = document.getElementById('nnBokehCanvas');
    var bCtx = bokehCanvas.getContext('2d');

    // Tông nền Ngọc trai (Pearl) duy nhất
    var PEARL = {
        c0: [0.962, 0.976, 0.998],
        c1: [0.835, 0.902, 0.994],
        c2: [0.165, 0.395, 0.915],
        c3: [0.990, 0.845, 0.420],
        ribbonStrength: 0.25,
        bokehColors: ['rgba(255,255,255,0.72)', 'rgba(59,130,246,0.18)', 'rgba(245,158,11,0.16)']
    };

    var width = window.innerWidth;
    var height = window.innerHeight;
    var targetMouse = { x: 0.5, y: 0.5 };
    var smoothMouse = { x: 0.5, y: 0.5 };
    var startTime = performance.now();
    var rafId = null;

    var gl = null;
    try { gl = shaderCanvas.getContext('webgl', { alpha: false, antialias: false, powerPreference: 'low-power' }); } catch (e) {}
    var program = null;
    var uniforms = {};

    if (gl) {
        var vsSource = 'attribute vec2 a_pos; void main() { gl_Position = vec4(a_pos, 0.0, 1.0); }';
        var fsSource =
            'precision mediump float;' +
            'uniform vec2 u_res; uniform float u_time; uniform vec2 u_mouse;' +
            'uniform vec3 u_c0; uniform vec3 u_c1; uniform vec3 u_c2; uniform vec3 u_c3; uniform float u_strength;' +
            'float hash(vec2 p){ p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }' +
            'float noise(vec2 p){ vec2 i = floor(p); vec2 f = fract(p); f = f*f*(3.0-2.0*f);' +
            '  return mix(mix(hash(i), hash(i+vec2(1.0,0.0)), f.x), mix(hash(i+vec2(0.0,1.0)), hash(i+vec2(1.0,1.0)), f.x), f.y); }' +
            'float fbm(vec2 p){ float v=0.0; float a=0.5; mat2 rot=mat2(0.80,0.60,-0.60,0.80);' +
            '  for(int i=0;i<3;i++){ v+=a*noise(p); p=rot*p*1.95; a*=0.5; } return v; }' +
            'void main(){' +
            '  vec2 uv = gl_FragCoord.xy / u_res.xy;' +
            '  float aspect = u_res.x / max(1.0, u_res.y);' +
            '  vec2 p = (uv - 0.5) * vec2(aspect, 1.0);' +
            '  vec2 m = (u_mouse - 0.5) * vec2(aspect, 1.0);' +
            '  float mDist = length(p - m);' +
            '  p += (p - m) * exp(-mDist * 2.2) * 0.04;' +
            '  float t = u_time * 0.12;' +
            '  vec2 q = vec2(fbm(p * 1.3 + vec2(t*0.5, t*0.25)), fbm(p * 1.3 + vec2(-t*0.35, t*0.45) + 4.2));' +
            '  vec2 r = vec2(fbm(p * 1.7 + 1.6*q + vec2(1.7, 9.2) + 0.2*t), fbm(p * 1.7 + 1.6*q + vec2(8.3, 2.8) - 0.18*t));' +
            '  float f = fbm(p * 1.35 + 1.9*r);' +
            '  float w1 = sin(p.x * 2.4 + r.x * 3.4 + t * 1.2) * 0.5 + 0.5;' +
            '  float w2 = cos(p.y * 2.1 - q.y * 3.1 - t * 0.9) * 0.5 + 0.5;' +
            '  float ribbon = smoothstep(0.35, 0.92, w1 * w2 + f * 0.35);' +
            '  float rim = pow(clamp(1.0 - abs(sin(p.x * 2.0 + r.x * 3.8 + t) - p.y * 0.7), 0.0, 1.0), 10.0);' +
            '  vec3 col = mix(u_c0, u_c1, smoothstep(0.15, 0.85, f));' +
            '  col = mix(col, u_c2, ribbon * u_strength);' +
            '  col = mix(col, u_c3, rim * (u_strength * 0.85) + pow(r.x, 3.0) * (u_strength * 0.3));' +
            '  gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);' +
            '}';
        function compile(type, src) {
            var s = gl.createShader(type);
            gl.shaderSource(s, src);
            gl.compileShader(s);
            return s;
        }
        program = gl.createProgram();
        gl.attachShader(program, compile(gl.VERTEX_SHADER, vsSource));
        gl.attachShader(program, compile(gl.FRAGMENT_SHADER, fsSource));
        gl.linkProgram(program);
        gl.useProgram(program);
        var buf = gl.createBuffer();
        gl.bindBuffer(gl.ARRAY_BUFFER, buf);
        gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 1, -1, -1, 1, 1, 1]), gl.STATIC_DRAW);
        var posLoc = gl.getAttribLocation(program, 'a_pos');
        gl.enableVertexAttribArray(posLoc);
        gl.vertexAttribPointer(posLoc, 2, gl.FLOAT, false, 0, 0);
        uniforms = {
            res: gl.getUniformLocation(program, 'u_res'),
            time: gl.getUniformLocation(program, 'u_time'),
            mouse: gl.getUniformLocation(program, 'u_mouse'),
            c0: gl.getUniformLocation(program, 'u_c0'),
            c1: gl.getUniformLocation(program, 'u_c1'),
            c2: gl.getUniformLocation(program, 'u_c2'),
            c3: gl.getUniformLocation(program, 'u_c3'),
            strength: gl.getUniformLocation(program, 'u_strength')
        };
    }

    var motes = [];
    function initMotes() {
        var colors = PEARL.bokehColors;
        motes = [];
        for (var i = 0; i < 18; i++) {
            var depth = Math.random();
            motes.push({
                x: Math.random() * width,
                y: Math.random() * height,
                r: 10 + (1 - depth) * 30,
                vx: (Math.random() - 0.5) * (0.14 + depth * 0.2),
                vy: -0.1 - Math.random() * 0.2,
                alpha: 0.2 + depth * 0.35,
                phase: Math.random() * Math.PI * 2,
                color: colors[Math.floor(Math.random() * colors.length)]
            });
        }
    }

    function drawBokeh(t) {
        if (!bCtx) return;
        bCtx.clearRect(0, 0, width, height);
        for (var i = 0; i < motes.length; i++) {
            var m = motes[i];
            m.phase += 0.01;
            m.x += m.vx + Math.sin(m.phase) * 0.12;
            m.y += m.vy;
            if (m.y < -m.r * 2) { m.y = height + m.r * 2; m.x = Math.random() * width; }
            if (m.x < -m.r * 2) m.x = width + m.r * 2;
            if (m.x > width + m.r * 2) m.x = -m.r * 2;
            var grad = bCtx.createRadialGradient(m.x, m.y, 0, m.x, m.y, m.r);
            grad.addColorStop(0, m.color);
            grad.addColorStop(0.55, m.color);
            grad.addColorStop(1, 'rgba(255,255,255,0)');
            bCtx.save();
            bCtx.globalAlpha = m.alpha * (0.75 + 0.25 * Math.sin(m.phase + t));
            bCtx.fillStyle = grad;
            bCtx.beginPath();
            bCtx.arc(m.x, m.y, m.r, 0, Math.PI * 2);
            bCtx.fill();
            bCtx.restore();
        }
    }

    function resize() {
        width = window.innerWidth;
        height = window.innerHeight;
        // Giữ dpr = 1 để nền lụa mượt và không tốn GPU/pin trên máy khách.
        shaderCanvas.width = Math.max(320, Math.floor(width * 0.75));
        shaderCanvas.height = Math.max(240, Math.floor(height * 0.75));
        if (gl) gl.viewport(0, 0, shaderCanvas.width, shaderCanvas.height);
        bokehCanvas.width = width;
        bokehCanvas.height = height;
        initMotes();
    }

    function render(now) {
        if (document.hidden) { rafId = null; return; }
        var elapsed = prefersReduced ? 1.5 : (now - startTime) * 0.001;
        smoothMouse.x += (targetMouse.x - smoothMouse.x) * 0.04;
        smoothMouse.y += (targetMouse.y - smoothMouse.y) * 0.04;

        if (gl && program) {
            gl.uniform2f(uniforms.res, shaderCanvas.width, shaderCanvas.height);
            gl.uniform1f(uniforms.time, elapsed);
            gl.uniform2f(uniforms.mouse, smoothMouse.x, 1.0 - smoothMouse.y);
            gl.uniform3fv(uniforms.c0, PEARL.c0);
            gl.uniform3fv(uniforms.c1, PEARL.c1);
            gl.uniform3fv(uniforms.c2, PEARL.c2);
            gl.uniform3fv(uniforms.c3, PEARL.c3);
            gl.uniform1f(uniforms.strength, PEARL.ribbonStrength);
            gl.drawArrays(gl.TRIANGLE_STRIP, 0, 4);
        }
        drawBokeh(elapsed);
        if (!prefersReduced) rafId = requestAnimationFrame(render);
    }

    window.addEventListener('resize', resize);
    window.addEventListener('mousemove', function (e) {
        targetMouse.x = e.clientX / Math.max(1, width);
        targetMouse.y = e.clientY / Math.max(1, height);
    }, { passive: true });
    document.addEventListener('visibilitychange', function () {
        if (!document.hidden && !prefersReduced && rafId === null) {
            rafId = requestAnimationFrame(render);
        }
    });

    resize();
    rafId = requestAnimationFrame(render);
})();
