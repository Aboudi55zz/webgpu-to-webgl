package com.example.browser

/**
 * Interactive local WebGPU game/demo scene that calls standard WebGPU APIs:
 * `navigator.gpu.requestAdapter()`, `device.createShaderModule()` (WGSL),
 * `createRenderPipeline()`, and `beginRenderPass()`.
 * Runs on native WebGPU when available, or seamlessly via the built-in
 * WebGPU -> WebGL2 Compatibility Runtime on unsupported phones.
 */
object WebGpuDemoPage {

    const val DEMO_URL = "https://gpu-browser.local/demo"

    val DEMO_HTML: String = """
        <!doctype html>
        <html lang="ar" dir="rtl">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
          <title>لعبة اختبار WebGPU</title>
          <style>
            * { box-sizing: border-box; margin: 0; padding: 0; user-select: none; -webkit-tap-highlight-color: transparent; }
            html, body {
              width: 100%; height: 100%; overflow: hidden;
              background: #0B1017; color: #EAF2FA;
              font-family: system-ui, -apple-system, sans-serif;
            }
            canvas { display: block; width: 100%; height: 100%; touch-action: none; }
            .hud {
              position: fixed; top: 12px; left: 12px; right: 12px;
              display: flex; justify-content: space-between; align-items: center;
              pointer-events: none; gap: 8px; flex-wrap: wrap;
            }
            .badge {
              background: rgba(17, 24, 34, 0.85);
              border: 1px solid rgba(0, 212, 255, 0.45);
              color: #00D4FF; padding: 6px 12px; border-radius: 999px;
              font-size: 12px; font-weight: 700; backdrop-filter: blur(8px);
            }
            .badge.ok { border-color: rgba(52, 211, 153, 0.55); color: #34D399; }
            .badge.fallback { border-color: rgba(251, 191, 36, 0.55); color: #FBBF24; }
            .footer {
              position: fixed; bottom: 18px; left: 16px; right: 16px;
              text-align: center; pointer-events: none;
              font-size: 13px; color: rgba(234, 242, 250, 0.82);
              text-shadow: 0 2px 6px rgba(0,0,0,0.6);
            }
          </style>
        </head>
        <body>
          <canvas id="gpuCanvas"></canvas>
          <div class="hud">
            <div id="modeBadge" class="badge">جاري تشغيل WebGPU…</div>
            <div id="fpsBadge" class="badge">FPS: --</div>
          </div>
          <div class="footer">المس الشاشة لتدوير المثلث واللون • يعمل تلقائياً عبر WebGPU أو جسر WebGL2</div>

          <script>
          (async function () {
            const canvas = document.getElementById('gpuCanvas');
            const modeBadge = document.getElementById('modeBadge');
            const fpsBadge = document.getElementById('fpsBadge');

            function resize() {
              const dpr = Math.min(window.devicePixelRatio || 1, 2);
              canvas.width = Math.max(300, Math.floor(window.innerWidth * dpr));
              canvas.height = Math.max(200, Math.floor(window.innerHeight * dpr));
            }
            resize();
            window.addEventListener('resize', resize);

            let pointerX = 0.0, pointerY = 0.0;
            function updatePointer(clientX, clientY) {
              pointerX = (clientX / window.innerWidth) * 2 - 1;
              pointerY = 1 - (clientY / window.innerHeight) * 2;
            }
            window.addEventListener('pointermove', e => updatePointer(e.clientX, e.clientY));
            window.addEventListener('touchmove', e => {
              if (e.touches[0]) updatePointer(e.touches[0].clientX, e.touches[0].clientY);
            }, { passive: true });

            if (!navigator.gpu) {
              modeBadge.textContent = 'WebGPU غير متاح';
              return;
            }

            const adapter = await navigator.gpu.requestAdapter();
            if (!adapter) {
              modeBadge.textContent = 'تعذر الحصول على محول WebGPU';
              return;
            }

            const isBridge = Boolean(adapter.__isPolyfillAdapter || adapter.isFallbackAdapter);
            modeBadge.textContent = isBridge
              ? 'يعمل عبر جسر WebGPU → WebGL2'
              : 'يعمل عبر محوّل WebGPU الأصلي';
            modeBadge.className = 'badge ' + (isBridge ? 'fallback' : 'ok');

            const device = await adapter.requestDevice();
            const ctx = canvas.getContext('webgpu');
            if (!ctx) {
              modeBadge.textContent = 'تعذر إنشاء سياق Canvas WebGPU';
              return;
            }
            const format = navigator.gpu.getPreferredCanvasFormat ? navigator.gpu.getPreferredCanvasFormat() : 'rgba8unorm';
            ctx.configure({ device, format, alphaMode: 'opaque' });

            const wgsl = `
              @group(0) @binding(0) var<uniform> uTime : vec4f;

              @vertex
              fn vs(@builtin(vertex_index) idx : u32) -> @builtin(position) vec4f {
                var pos = array<vec2f, 3>(
                  vec2f( 0.0,  0.62),
                  vec2f(-0.56, -0.42),
                  vec2f( 0.56, -0.42)
                );
                let p = pos[idx];
                let c = cos(uTime.x);
                let s = sin(uTime.x);
                let rx = p.x * c - p.y * s + uTime.y * 0.25;
                let ry = p.x * s + p.y * c + uTime.z * 0.25;
                return vec4f(rx, ry, 0.0, 1.0);
              }

              @fragment
              fn fs() -> @location(0) vec4f {
                let g = 0.55 + 0.45 * sin(uTime.x * 1.4);
                let b = 0.65 + 0.35 * cos(uTime.x * 0.9);
                return vec4f(0.05, g, b, 1.0);
              }
            `;

            const module = device.createShaderModule({ code: wgsl });
            const pipeline = device.createRenderPipeline({
              layout: 'auto',
              vertex: { module, entryPoint: 'vs' },
              fragment: { module, entryPoint: 'fs', targets: [{ format }] },
              primitive: { topology: 'triangle-list' }
            });

            const uniformBuf = device.createBuffer({
              size: 16,
              usage: GPUBufferUsage.UNIFORM | GPUBufferUsage.COPY_DST
            });
            const bindGroup = device.createBindGroup({
              layout: pipeline.getBindGroupLayout(0),
              entries: [{ binding: 0, resource: { buffer: uniformBuf } }]
            });

            const uArray = new Float32Array(4);
            let frames = 0;
            let lastFpsTime = performance.now();
            const startTime = performance.now();

            function frame(now) {
              const t = (now - startTime) * 0.001;
              uArray[0] = t;
              uArray[1] = pointerX;
              uArray[2] = pointerY;
              uArray[3] = 1.0;
              device.queue.writeBuffer(uniformBuf, 0, uArray);

              const bgR = 0.04 + 0.04 * (0.5 + 0.5 * Math.sin(t * 0.7));
              const bgG = 0.07 + 0.05 * (0.5 + 0.5 * Math.cos(t * 0.5));
              const bgB = 0.12 + 0.08 * (0.5 + 0.5 * Math.sin(t * 0.4));

              const encoder = device.createCommandEncoder();
              const pass = encoder.beginRenderPass({
                colorAttachments: [{
                  view: ctx.getCurrentTexture().createView(),
                  clearValue: { r: bgR, g: bgG, b: bgB, a: 1.0 },
                  loadOp: 'clear',
                  storeOp: 'store'
                }]
              });
              pass.setPipeline(pipeline);
              pass.setBindGroup(0, bindGroup);
              pass.draw(3);
              pass.end();
              device.queue.submit([encoder.finish()]);

              frames++;
              if (now - lastFpsTime >= 500) {
                const fps = Math.round((frames * 1000) / (now - lastFpsTime));
                fpsBadge.textContent = 'FPS: ' + fps;
                frames = 0;
                lastFpsTime = now;
              }
              requestAnimationFrame(frame);
            }
            requestAnimationFrame(frame);
          })();
          </script>
        </body>
        </html>
    """.trimIndent()
}
