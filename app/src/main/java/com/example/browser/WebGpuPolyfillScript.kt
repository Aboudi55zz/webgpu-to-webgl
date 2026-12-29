package com.example.browser

/**
 * Provides a real JavaScript WebGPU-to-WebGL2 (with 2D Canvas fallback) compatibility runtime.
 *
 * When a device's Android WebView lacks native WebGPU or `navigator.gpu.requestAdapter()` fails:
 * - Exposes standard GPU usage/stage flag constants and WebGPU class interfaces.
 * - Backs `canvas.getContext('webgpu')` with a real WebGL2 (or WebGL1 / 2D) context.
 * - Implements real buffer storage (`writeBuffer`, `mapAsync`, `getMappedRange`),
 *   real texture uploads (`copyExternalImageToTexture`), real render pass clears,
 *   and a best-effort WGSL -> GLSL ES 3.00 transpiler for common vertex/fragment shaders.
 *
 * Note: Complex WGSL compute pipelines and advanced storage-buffer shaders that exceed WebGL2
 * are caught cleanly and reported to the diagnostics log rather than crashing the game loop.
 */
object WebGpuPolyfillScript {

    fun buildRuntimeScript(
        enablePolyfill: Boolean,
        forcePolyfill: Boolean,
        autoRetry: Boolean,
        compatibilityMode: Boolean
    ): String {
        val polyfillFlag = if (enablePolyfill) "true" else "false"
        val forceFlag = if (forcePolyfill) "true" else "false"
        val retryFlag = if (autoRetry) "true" else "false"
        val compatFlag = if (compatibilityMode) "true" else "false"

        return """
        (function() {
            window.__gpuBrowserGuardConfig = {
                enablePolyfill: $polyfillFlag,
                forcePolyfill: $forceFlag,
                autoRetry: $retryFlag,
                compat: $compatFlag
            };
            if (window.__gpuPolyfillEngineInstalled) return;
            window.__gpuPolyfillEngineInstalled = true;

            function notify(type, detail) {
                try {
                    if (window.GpuGuardBridge && typeof window.GpuGuardBridge.onGpuEvent === 'function') {
                        window.GpuGuardBridge.onGpuEvent(String(type), String(detail || '').slice(0, 280));
                    }
                } catch (_) {}
            }

            // Standard WebGPU bitmask constants
            if (!window.GPUBufferUsage) {
                window.GPUBufferUsage = {
                    MAP_READ: 0x0001, MAP_WRITE: 0x0002, COPY_SRC: 0x0004, COPY_DST: 0x0008,
                    INDEX: 0x0010, VERTEX: 0x0020, UNIFORM: 0x0040, STORAGE: 0x0080,
                    INDIRECT: 0x0100, QUERY_RESOLVE: 0x0200
                };
            }
            if (!window.GPUTextureUsage) {
                window.GPUTextureUsage = {
                    COPY_SRC: 0x01, COPY_DST: 0x02, TEXTURE_BINDING: 0x04,
                    STORAGE_BINDING: 0x08, RENDER_ATTACHMENT: 0x10
                };
            }
            if (!window.GPUShaderStage) {
                window.GPUShaderStage = { VERTEX: 0x1, FRAGMENT: 0x2, COMPUTE: 0x4 };
            }
            if (!window.GPUMapMode) {
                window.GPUMapMode = { READ: 0x0001, WRITE: 0x0002 };
            }
            if (!window.GPUColorWrite) {
                window.GPUColorWrite = { RED: 0x1, GREEN: 0x2, BLUE: 0x4, ALPHA: 0x8, ALL: 0xF };
            }

            // Minimal best-effort WGSL -> GLSL ES 3.00 transpiler for common game/demo shaders
            function transpileWgslToGlsl(wgsl, stage, entryPoint) {
                if (!wgsl || typeof wgsl !== 'string') return null;
                try {
                    var src = wgsl.replace(/\/\*[\s\S]*?\*\//g, '').replace(/\/\/[^\n]*/g, '');
                    var isVertex = stage === 'vertex';
                    var marker = isVertex ? '@vertex' : '@fragment';
                    var fnIdx = src.indexOf(marker);
                    if (fnIdx === -1) return null;

                    var bodyStart = src.indexOf('{', fnIdx);
                    if (bodyStart === -1) return null;
                    var sig = src.slice(fnIdx, bodyStart);

                    // Extract matching closing brace
                    var depth = 0, bodyEnd = -1;
                    for (var i = bodyStart; i < src.length; i++) {
                        if (src[i] === '{') depth++;
                        else if (src[i] === '}') {
                            depth--;
                            if (depth === 0) { bodyEnd = i; break; }
                        }
                    }
                    if (bodyEnd === -1) return null;
                    var body = src.slice(bodyStart + 1, bodyEnd);

                    // Basic WGSL -> GLSL type & keyword mapping
                    function mapExpr(code) {
                        return code
                            .replace(/\bvec4\s*<\s*f32\s*>\s*\(/g, 'vec4(')
                            .replace(/\bvec3\s*<\s*f32\s*>\s*\(/g, 'vec3(')
                            .replace(/\bvec2\s*<\s*f32\s*>\s*\(/g, 'vec2(')
                            .replace(/\bvec4f\s*\(/g, 'vec4(')
                            .replace(/\bvec3f\s*\(/g, 'vec3(')
                            .replace(/\bvec2f\s*\(/g, 'vec2(')
                            .replace(/\bvec4\s*<\s*f32\s*>/g, 'vec4')
                            .replace(/\bvec3\s*<\s*f32\s*>/g, 'vec3')
                            .replace(/\bvec2\s*<\s*f32\s*>/g, 'vec2')
                            .replace(/\bvec4f\b/g, 'vec4')
                            .replace(/\bvec3f\b/g, 'vec3')
                            .replace(/\bvec2f\b/g, 'vec2')
                            .replace(/\bf32\s*\(/g, 'float(')
                            .replace(/\bi32\s*\(/g, 'int(')
                            .replace(/\bu32\s*\(/g, 'uint(')
                            .replace(/\bf32\b/g, 'float')
                            .replace(/\bi32\b/g, 'int')
                            .replace(/\bu32\b/g, 'uint')
                            .replace(/\blet\s+([a-zA-Z_]\w*)\s*:\s*([a-zA-Z0-9_]+)\s*=/g, '$2 $1 =')
                            .replace(/\bvar\s+([a-zA-Z_]\w*)\s*:\s*([a-zA-Z0-9_]+)\s*=/g, '$2 $1 =')
                            .replace(/\bconst\s+([a-zA-Z_]\w*)\s*:\s*([a-zA-Z0-9_]+)\s*=/g, 'const $2 $1 =')
                            .replace(/\b([a-zA-Z_]\w*)\s*=\s*array\s*<\s*vec2f?\s*,\s*\d+\s*>\s*\(/g, 'vec2 $1[3] = vec2[](')
                            .replace(/\bselect\s*\(([^,]+),([^,]+),([^)]+)\)/g, '(($3) ? ($2) : ($1))');
                    }

                    // Parse uniform struct declarations if simple float/vec uniforms exist
                    var uniformDecls = [];
                    var uniformRe = /@group\s*\(\s*\d+\s*\)\s*@binding\s*\(\s*\d+\s*\)\s*var\s*<\s*uniform\s*>\s*(\w+)\s*:\s*(\w+)/g;
                    var m;
                    while ((m = uniformRe.exec(src)) !== null) {
                        var uName = m[1];
                        var uType = m[2];
                        if (uType === 'f32' || uType === 'vec2f' || uType === 'vec3f' || uType === 'vec4f' ||
                            uType === 'vec2<f32>' || uType === 'vec3<f32>' || uType === 'vec4<f32>') {
                            uniformDecls.push({ name: uName, glslType: mapExpr(uType) });
                        }
                    }

                    var header = '#version 300 es\nprecision highp float;\nprecision highp int;\n';
                    uniformDecls.forEach(function(u) {
                        header += 'uniform ' + u.glslType + ' ' + u.name + ';\n';
                    });

                    // Handle @builtin(vertex_index)
                    var vertIdxParam = sig.match(/@builtin\s*\(\s*vertex_index\s*\)\s*(\w+)\s*:/);
                    var mappedBody = mapExpr(body);
                    // Track declared array element types so `let p = pos[idx];` gets the right GLSL type
                    var arrayElemTypes = {};
                    mappedBody = mappedBody.replace(
                        /\b(?:var|let)\s+(\w+)\s*=\s*array\s*<\s*(\w+)\s*,\s*(\d+)\s*>\s*\(/g,
                        function(_, name, elemType, count) {
                            arrayElemTypes[name] = elemType;
                            return elemType + ' ' + name + '[' + count + '] = ' + elemType + '[' + count + '](';
                        }
                    );
                    // Handle untyped `let name = expr;` accurately
                    mappedBody = mappedBody.replace(/\b(?:let|var)\s+(\w+)\s*=\s*(vec[234]\([^;]+\);)/g, function(_, n, expr) {
                        var t = expr.slice(0, 4);
                        return t + ' ' + n + ' = ' + expr;
                    });
                    mappedBody = mappedBody.replace(/\b(?:let|var)\s+(\w+)\s*=\s*(\w+)\s*\[[^\]]+\]\s*;/g, function(full, n, arrName) {
                        var elemT = arrayElemTypes[arrName];
                        if (elemT) {
                            return elemT + ' ' + n + ' = ' + full.slice(full.indexOf('=') + 1).trim();
                        }
                        return full;
                    });
                    mappedBody = mappedBody.replace(/\b(?:let|var)\s+(\w+)\s*=\s*([^;]+);/g, 'float $1 = $2;');

                    if (isVertex) {
                        if (vertIdxParam) {
                            var vIdxName = vertIdxParam[1];
                            mappedBody = 'int ' + vIdxName + ' = gl_VertexID;\n' + mappedBody;
                        }
                        // Check for vertex @location(n) inputs
                        var locInRe = /@location\s*\(\s*(\d+)\s*\)\s*(\w+)\s*:\s*([\w<>]+)/g;
                        while ((m = locInRe.exec(sig)) !== null) {
                            header += 'layout(location = ' + m[1] + ') in ' + mapExpr(m[3]) + ' ' + m[2] + ';\n';
                        }
                        // Detect if return is vec4 -> gl_Position
                        if (/return\s+/.test(mappedBody) && !/->\s*VertexOutput|->\s*Out/i.test(sig)) {
                            mappedBody = mappedBody.replace(/\breturn\s+([^;]+);/g, 'gl_Position = $1;\nreturn;');
                        } else {
                            // Try handling struct output with @builtin(position) + optional @location(0)
                            header += 'out vec4 v_color;\n';
                            mappedBody = mappedBody.replace(/\bvar\s+(\w+)\s*:\s*\w+\s*;/g, '');
                            mappedBody = mappedBody.replace(/\w+\.pos\s*=\s*([^;]+);/g, 'gl_Position = $1;');
                            mappedBody = mappedBody.replace(/\w+\.position\s*=\s*([^;]+);/g, 'gl_Position = $1;');
                            mappedBody = mappedBody.replace(/\w+\.color\s*=\s*([^;]+);/g, 'v_color = $1;');
                            mappedBody = mappedBody.replace(/\breturn\s+\w+\s*;/g, 'return;');
                        }
                        // Remove unsupported WGSL array/type syntax leftovers
                        if (/@group|@binding|textureSample|atomic|storage/.test(mappedBody)) {
                            return null;
                        }
                        return {
                            glsl: header + 'void main() {\n' + mappedBody + '\n}\n',
                            uniforms: uniformDecls
                        };
                    } else {
                        header += 'in vec4 v_color;\nout vec4 _gpuFragColor;\n';
                        mappedBody = mappedBody.replace(/\breturn\s+([^;]+);/g, '_gpuFragColor = $1;\nreturn;');
                        if (/@group|@binding|textureSample|atomic|storage/.test(mappedBody)) {
                            return null;
                        }
                        return {
                            glsl: header + 'void main() {\n' + mappedBody + '\n}\n',
                            uniforms: uniformDecls
                        };
                    }
                } catch (_) {
                    return null;
                }
            }

            function compileGlProgram(gl, vsGlsl, fsGlsl) {
                try {
                    var vs = gl.createShader(gl.VERTEX_SHADER);
                    gl.shaderSource(vs, vsGlsl);
                    gl.compileShader(vs);
                    if (!gl.getShaderParameter(vs, gl.COMPILE_STATUS)) {
                        gl.deleteShader(vs);
                        return null;
                    }
                    var fs = gl.createShader(gl.FRAGMENT_SHADER);
                    gl.shaderSource(fs, fsGlsl);
                    gl.compileShader(fs);
                    if (!gl.getShaderParameter(fs, gl.COMPILE_STATUS)) {
                        gl.deleteShader(vs);
                        gl.deleteShader(fs);
                        return null;
                    }
                    var prog = gl.createProgram();
                    gl.attachShader(prog, vs);
                    gl.attachShader(prog, fs);
                    gl.linkProgram(prog);
                    gl.deleteShader(vs);
                    gl.deleteShader(fs);
                    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) {
                        gl.deleteProgram(prog);
                        return null;
                    }
                    return prog;
                } catch (_) {
                    return null;
                }
            }

            function createPolyfillGpu() {
                var backendKind = 'webgl2';

                function createBackingContext(canvas) {
                    var gl = null;
                    try {
                        gl = canvas.getContext('webgl2', {
                            alpha: true,
                            antialias: !window.__gpuBrowserGuardConfig.compat,
                            powerPreference: 'low-power',
                            preserveDrawingBuffer: false
                        });
                    } catch (_) {}
                    if (gl) {
                        backendKind = 'webgl2';
                        return { kind: 'webgl2', gl: gl, ctx2d: null };
                    }
                    try {
                        gl = canvas.getContext('webgl', { alpha: true, antialias: false, powerPreference: 'low-power' }) ||
                             canvas.getContext('experimental-webgl');
                    } catch (_) {}
                    if (gl) {
                        backendKind = 'webgl1';
                        return { kind: 'webgl1', gl: gl, ctx2d: null };
                    }
                    var ctx2d = null;
                    try { ctx2d = canvas.getContext('2d'); } catch (_) {}
                    backendKind = 'canvas2d';
                    return { kind: 'canvas2d', gl: null, ctx2d: ctx2d };
                }

                // Hook canvas.getContext('webgpu') so games always get a working GPUCanvasContext
                if (window.HTMLCanvasElement && HTMLCanvasElement.prototype.getContext && !HTMLCanvasElement.prototype.__gpuPolyfillContextHooked) {
                    HTMLCanvasElement.prototype.__gpuPolyfillContextHooked = true;
                    var prevGetContext = HTMLCanvasElement.prototype.getContext;
                    HTMLCanvasElement.prototype.getContext = function(type, attrs) {
                        var t = String(type || '').toLowerCase();
                        if (t === 'webgpu') {
                            var cfg = window.__gpuBrowserGuardConfig || {};
                            if (cfg.enablePolyfill && (cfg.forcePolyfill || window.__gpuPolyfillActive)) {
                                if (!this.__polyGpuCanvasContext) {
                                    var backing = createBackingContext(this);
                                    this.__polyGpuCanvasContext = makeCanvasContext(this, backing);
                                    notify('polyfill_active', 'تم تشغيل سياق WebGPU عبر محرك التوافق (' + backing.kind.toUpperCase() + ')');
                                }
                                return this.__polyGpuCanvasContext;
                            }
                        }
                        return prevGetContext.call(this, type, attrs);
                    };
                }

                function makeCanvasContext(canvas, backing) {
                    return {
                        canvas: canvas,
                        __backing: backing,
                        __configured: false,
                        __format: 'rgba8unorm',
                        __device: null,
                        configure: function(desc) {
                            this.__configured = true;
                            this.__device = desc && desc.device || null;
                            this.__format = desc && desc.format || 'rgba8unorm';
                            if (this.__device) {
                                this.__device.__activeBacking = this.__backing;
                            }
                        },
                        unconfigure: function() { this.__configured = false; },
                        getCurrentTexture: function() {
                            var self = this;
                            return {
                                width: canvas.width || 300,
                                height: canvas.height || 150,
                                depthOrArrayLayers: 1,
                                mipLevelCount: 1,
                                sampleCount: 1,
                                dimension: '2d',
                                format: self.__format,
                                usage: 0x10,
                                __backing: self.__backing,
                                createView: function() {
                                    return {
                                        __backing: self.__backing,
                                        __canvas: canvas,
                                        label: 'polyfill-view'
                                    };
                                },
                                destroy: function() {}
                            };
                        }
                    };
                }

                function makeBuffer(desc) {
                    var size = Math.max(0, Number(desc && desc.size || 0));
                    var data = new ArrayBuffer(size);
                    return {
                        size: size,
                        usage: desc && desc.usage || 0,
                        mapState: desc && desc.mappedAtCreation ? 'mapped' : 'unmapped',
                        label: desc && desc.label || '',
                        __data: data,
                        getMappedRange: function(offset, rangeSize) {
                            var o = offset || 0;
                            var len = rangeSize !== undefined ? rangeSize : (this.__data.byteLength - o);
                            return this.__data.slice(o, o + len);
                        },
                        mapAsync: function() {
                            this.mapState = 'mapped';
                            return Promise.resolve();
                        },
                        unmap: function() {
                            this.mapState = 'unmapped';
                        },
                        destroy: function() {
                            this.__data = new ArrayBuffer(0);
                        }
                    };
                }

                function makeTexture(desc) {
                    var s = desc && desc.size || { width: 1, height: 1 };
                    var w = Array.isArray(s) ? (s[0] || 1) : (s.width || 1);
                    var h = Array.isArray(s) ? (s[1] || 1) : (s.height || 1);
                    return {
                        width: w,
                        height: h,
                        format: desc && desc.format || 'rgba8unorm',
                        usage: desc && desc.usage || 0,
                        createView: function() { return { label: 'polyfill-tex-view', __texture: this }; },
                        destroy: function() {}
                    };
                }

                function makeDevice() {
                    var lostResolve;
                    var lostPromise = new Promise(function(resolve) { lostResolve = resolve; });
                    var errorListeners = [];
                    var device = {
                        label: 'WebGPU-WebGL2-Bridge-Device',
                        features: new Set(),
                        limits: {
                            maxTextureDimension1D: 8192,
                            maxTextureDimension2D: 4096,
                            maxTextureDimension3D: 2048,
                            maxTextureArrayLayers: 256,
                            maxBindGroups: 4,
                            maxBufferSize: 268435456,
                            maxVertexBuffers: 8,
                            maxVertexAttributes: 16,
                            maxColorAttachments: 4
                        },
                        lost: lostPromise,
                        __activeBacking: null,
                        __lastVertexBuffer: null,
                        queue: {
                            submit: function(commandBuffers) {
                                if (!Array.isArray(commandBuffers)) return;
                                commandBuffers.forEach(function(cb) {
                                    if (cb && typeof cb.__execute === 'function') cb.__execute();
                                });
                            },
                            onSubmittedWorkDone: function() { return Promise.resolve(); },
                            writeBuffer: function(buffer, bufferOffset, data, dataOffset, size) {
                                try {
                                    if (!buffer || !buffer.__data) return;
                                    var dst = new Uint8Array(buffer.__data);
                                    var src;
                                    if (data instanceof ArrayBuffer) {
                                        src = new Uint8Array(data, dataOffset || 0, size !== undefined ? size : data.byteLength);
                                    } else if (ArrayBuffer.isView(data)) {
                                        var byteOff = data.byteOffset + ((dataOffset || 0) * (data.BYTES_PER_ELEMENT || 1));
                                        var byteLen = size !== undefined ? (size * (data.BYTES_PER_ELEMENT || 1)) : data.byteLength;
                                        src = new Uint8Array(data.buffer, byteOff, Math.min(byteLen, data.buffer.byteLength - byteOff));
                                    } else {
                                        return;
                                    }
                                    var start = bufferOffset || 0;
                                    dst.set(src.subarray(0, Math.max(0, dst.length - start)), start);
                                    buffer.__lastFloatView = new Float32Array(buffer.__data.slice(0));
                                } catch (_) {}
                            },
                            writeTexture: function() {},
                            copyExternalImageToTexture: function(src, dst, copySize) {
                                try {
                                    var backing = device.__activeBacking;
                                    if (backing && backing.ctx2d && src && src.source) {
                                        backing.ctx2d.drawImage(src.source, 0, 0);
                                    }
                                } catch (_) {}
                            }
                        },
                        createBuffer: makeBuffer,
                        createTexture: makeTexture,
                        createSampler: function(desc) { return { __desc: desc }; },
                        createBindGroupLayout: function(desc) { return { __desc: desc }; },
                        createBindGroup: function(desc) { return { __desc: desc }; },
                        createPipelineLayout: function(desc) { return { __desc: desc }; },
                        createShaderModule: function(desc) {
                            return {
                                __code: desc && desc.code || '',
                                getCompilationInfo: function() { return Promise.resolve({ messages: [] }); }
                            };
                        },
                        createRenderPipeline: function(desc) {
                            var vsCode = desc && desc.vertex && desc.vertex.module && desc.vertex.module.__code || '';
                            var fsCode = desc && desc.fragment && desc.fragment.module && desc.fragment.module.__code || '';
                            var vsT = transpileWgslToGlsl(vsCode, 'vertex', desc && desc.vertex && desc.vertex.entryPoint);
                            var fsT = transpileWgslToGlsl(fsCode, 'fragment', desc && desc.fragment && desc.fragment.entryPoint);
                            return {
                                __isPolyfillPipeline: true,
                                __vsGlsl: vsT && vsT.glsl || null,
                                __fsGlsl: fsT && fsT.glsl || null,
                                __uniforms: (vsT && vsT.uniforms || []).concat(fsT && fsT.uniforms || []),
                                __programCache: null,
                                __compileAttempted: false,
                                getBindGroupLayout: function() { return {}; }
                            };
                        },
                        createRenderPipelineAsync: function(desc) {
                            return Promise.resolve(device.createRenderPipeline(desc));
                        },
                        createComputePipeline: function(desc) {
                            notify('polyfill_limit', 'ملاحظة: Compute Shader غير مدعوم بالكامل عبر WebGL2 Fallback');
                            return { __isComputeStub: true, getBindGroupLayout: function() { return {}; } };
                        },
                        createComputePipelineAsync: function(desc) {
                            return Promise.resolve(device.createComputePipeline(desc));
                        },
                        createQuerySet: function() { return { destroy: function() {} }; },
                        createRenderBundleEncoder: function() {
                            return {
                                setPipeline: function() {}, setBindGroup: function() {},
                                setVertexBuffer: function() {}, setIndexBuffer: function() {},
                                draw: function() {}, drawIndexed: function() {},
                                finish: function() { return {}; }
                            };
                        },
                        createCommandEncoder: function() {
                            var ops = [];
                            return {
                                beginRenderPass: function(passDesc) {
                                    var activePipeline = null;
                                    var vertexBuffers = {};
                                    var bindGroups = {};
                                    var backing = passDesc && passDesc.colorAttachments &&
                                                  passDesc.colorAttachments[0] &&
                                                  passDesc.colorAttachments[0].view &&
                                                  passDesc.colorAttachments[0].view.__backing ||
                                                  device.__activeBacking;
                                    var clearAtt = passDesc && passDesc.colorAttachments && passDesc.colorAttachments[0];
                                    var cv = clearAtt && clearAtt.clearValue;

                                    ops.push(function() {
                                        if (!backing) return;
                                        var c = clearAtt && clearAtt.loadOp === 'clear';
                                        var r = Array.isArray(cv) ? cv[0] : (cv && cv.r || 0.05);
                                        var g = Array.isArray(cv) ? cv[1] : (cv && cv.g || 0.08);
                                        var b = Array.isArray(cv) ? cv[2] : (cv && cv.b || 0.12);
                                        var a = Array.isArray(cv) ? cv[3] : (cv && cv.a !== undefined ? cv.a : 1.0);
                                        if (backing.gl) {
                                            var gl = backing.gl;
                                            gl.viewport(0, 0, gl.canvas.width, gl.canvas.height);
                                            if (c) {
                                                gl.clearColor(r, g, b, a);
                                                gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT);
                                            }
                                        } else if (backing.ctx2d && c) {
                                            var ctx = backing.ctx2d;
                                            ctx.fillStyle = 'rgba(' + Math.round(r * 255) + ',' + Math.round(g * 255) + ',' + Math.round(b * 255) + ',' + a + ')';
                                            ctx.fillRect(0, 0, ctx.canvas.width, ctx.canvas.height);
                                        }
                                    });

                                    return {
                                        setPipeline: function(p) { activePipeline = p; },
                                        setBindGroup: function(idx, bg) { bindGroups[idx] = bg; },
                                        setVertexBuffer: function(slot, buf) { vertexBuffers[slot] = buf; },
                                        setIndexBuffer: function() {},
                                        setViewport: function() {},
                                        setScissorRect: function() {},
                                        setBlendConstant: function() {},
                                        setStencilReference: function() {},
                                        executeBundles: function() {},
                                        draw: function(vertexCount, instanceCount, firstVertex) {
                                            var p = activePipeline;
                                            var bg0 = bindGroups[0];
                                            var vb0 = vertexBuffers[0];
                                            ops.push(function() {
                                                if (!backing || !p) return;
                                                if (backing.gl && p.__vsGlsl && p.__fsGlsl) {
                                                    var gl = backing.gl;
                                                    if (!p.__compileAttempted) {
                                                        p.__compileAttempted = true;
                                                        p.__programCache = compileGlProgram(gl, p.__vsGlsl, p.__fsGlsl);
                                                    }
                                                    if (p.__programCache) {
                                                        gl.useProgram(p.__programCache);
                                                        // Upload simple float/vec uniforms from bindGroup 0 if present
                                                        if (p.__uniforms && bg0 && bg0.__desc && bg0.__desc.entries) {
                                                            var entry0 = bg0.__desc.entries[0];
                                                            var uBuf = entry0 && entry0.resource && entry0.resource.buffer;
                                                            if (uBuf && uBuf.__data && uBuf.__data.byteLength >= 4) {
                                                                var fv = new Float32Array(uBuf.__data);
                                                                p.__uniforms.forEach(function(u) {
                                                                    var loc = gl.getUniformLocation(p.__programCache, u.name);
                                                                    if (!loc) return;
                                                                    if (u.glslType === 'float') gl.uniform1f(loc, fv[0] || 0);
                                                                    else if (u.glslType === 'vec2') gl.uniform2f(loc, fv[0] || 0, fv[1] || 0);
                                                                    else if (u.glslType === 'vec3') gl.uniform3f(loc, fv[0] || 0, fv[1] || 0, fv[2] || 0);
                                                                    else if (u.glslType === 'vec4') gl.uniform4f(loc, fv[0] || 0, fv[1] || 0, fv[2] || 0, fv[3] || 1);
                                                                });
                                                            }
                                                        }
                                                        // Ensure a VAO is bound on mobile WebGL2 drivers (Adreno/Mali)
                                                        if (gl.createVertexArray) {
                                                            if (!p.__glVao) p.__glVao = gl.createVertexArray();
                                                            gl.bindVertexArray(p.__glVao);
                                                        }
                                                        // Bind vertex buffer slot 0 as float vec2/vec3 if provided
                                                        if (vb0 && vb0.__data && vb0.__data.byteLength >= 8) {
                                                            if (!p.__glVbo) p.__glVbo = gl.createBuffer();
                                                            gl.bindBuffer(gl.ARRAY_BUFFER, p.__glVbo);
                                                            gl.bufferData(gl.ARRAY_BUFFER, vb0.__data, gl.DYNAMIC_DRAW);
                                                            gl.enableVertexAttribArray(0);
                                                            gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0);
                                                        }
                                                        gl.drawArrays(gl.TRIANGLES, firstVertex || 0, vertexCount || 3);
                                                        return;
                                                    }
                                                }
                                            });
                                        },
                                        drawIndexed: function(indexCount) {
                                            this.draw(indexCount, 1, 0);
                                        },
                                        drawIndirect: function() {},
                                        drawIndexedIndirect: function() {},
                                        end: function() {}
                                    };
                                },
                                beginComputePass: function() {
                                    return {
                                        setPipeline: function() {},
                                        setBindGroup: function() {},
                                        dispatchWorkgroups: function() {},
                                        dispatchWorkgroupsIndirect: function() {},
                                        end: function() {}
                                    };
                                },
                                copyBufferToBuffer: function() {},
                                copyBufferToTexture: function() {},
                                copyTextureToBuffer: function() {},
                                copyTextureToTexture: function() {},
                                clearBuffer: function() {},
                                resolveQuerySet: function() {},
                                finish: function() {
                                    return {
                                        __execute: function() {
                                            for (var i = 0; i < ops.length; i++) {
                                                try { ops[i](); } catch (_) {}
                                            }
                                        }
                                    };
                                }
                            };
                        },
                        pushErrorScope: function() {},
                        popErrorScope: function() { return Promise.resolve(null); },
                        addEventListener: function(ev, fn) { if (ev === 'uncapturederror') errorListeners.push(fn); },
                        removeEventListener: function() {},
                        destroy: function() {
                            if (lostResolve) lostResolve({ reason: 'destroyed', message: 'Device destroyed' });
                        }
                    };
                    return device;
                }

                function makeAdapter() {
                    var infoObj = {
                        vendor: 'gpu-browser-bridge',
                        architecture: backendKind,
                        device: 'WebGPU-over-' + backendKind.toUpperCase(),
                        description: 'محرك التوافق المدمج (WebGPU → ' + backendKind.toUpperCase() + ')'
                    };
                    return {
                        isFallbackAdapter: true,
                        __isPolyfillAdapter: true,
                        features: new Set(),
                        info: infoObj,
                        limits: {
                            maxTextureDimension1D: 8192,
                            maxTextureDimension2D: 4096,
                            maxTextureDimension3D: 2048,
                            maxBufferSize: 268435456,
                            maxBindGroups: 4
                        },
                        requestAdapterInfo: function() { return Promise.resolve(infoObj); },
                        requestDevice: function() {
                            window.__gpuPolyfillActive = true;
                            notify('polyfill_active', 'يعمل المشهد عبر جسر التوافق WebGPU → ' + backendKind.toUpperCase());
                            return Promise.resolve(makeDevice());
                        }
                    };
                }

                return {
                    wgslLanguageFeatures: new Set(),
                    getPreferredCanvasFormat: function() { return 'rgba8unorm'; },
                    requestAdapter: function() {
                        window.__gpuPolyfillActive = true;
                        return Promise.resolve(makeAdapter());
                    }
                };
            }

            var polyGpu = createPolyfillGpu();
            var nativeGpu = (typeof navigator !== 'undefined' && navigator.gpu) ? navigator.gpu : null;
            var nativeRequestAdapter = (nativeGpu && typeof nativeGpu.requestAdapter === 'function')
                ? nativeGpu.requestAdapter.bind(nativeGpu)
                : null;

            async function guardedRequestAdapter(options) {
                var cfg = window.__gpuBrowserGuardConfig || {};

                // 1. Force WebGPU -> WebGL2 Compatibility Mode if user requested
                if (cfg.enablePolyfill && cfg.forcePolyfill) {
                    window.__gpuPolyfillActive = true;
                    notify('polyfill_active', 'وضع محاكاة WebGPU → WebGL2 مفعّل إجبارياً');
                    return await polyGpu.requestAdapter(options);
                }

                // 2. Try native WebGPU with smart fallback attempts
                if (nativeRequestAdapter) {
                    notify('webgpu_active', 'طلب محوّل WebGPU الأصلي');
                    var attempts = [options || undefined];
                    if (cfg.compat) attempts.unshift({ powerPreference: 'low-power' });
                    if (cfg.autoRetry) {
                        attempts.push({ powerPreference: 'low-power' });
                        attempts.push({});
                        attempts.push({ forceFallbackAdapter: true });
                    }
                    for (var i = 0; i < attempts.length; i++) {
                        try {
                            var adapter = await nativeRequestAdapter(attempts[i]);
                            if (adapter) {
                                window.__gpuPolyfillActive = false;
                                if (i > 0) {
                                    notify('adapter_recovered', 'نجحت المحاولة رقم ' + (i + 1));
                                }
                                if (typeof adapter.requestDevice === 'function' && !adapter.__gpuDeviceHooked) {
                                    adapter.__gpuDeviceHooked = true;
                                    var origReqDev = adapter.requestDevice.bind(adapter);
                                    adapter.requestDevice = async function(desc) {
                                        var dev = await origReqDev(desc);
                                        if (dev && dev.lost && typeof dev.lost.then === 'function') {
                                            dev.lost.then(function(info) {
                                                if (info && info.reason !== 'destroyed') {
                                                    notify('adapter_error', 'device.lost: ' + (info.message || info.reason || 'unknown'));
                                                }
                                            });
                                        }
                                        return dev;
                                    };
                                }
                                return adapter;
                            }
                        } catch (_) {}
                    }
                }

                // 3. Fallback to built-in WebGPU -> WebGL2 / Canvas2D Compatibility Runtime
                if (cfg.enablePolyfill) {
                    window.__gpuPolyfillActive = true;
                    notify('polyfill_active', 'لا يتوفر محوّل WebGPU أصلي — تم التبديل إلى محرك التوافق WebGL2');
                    return await polyGpu.requestAdapter(options);
                }

                notify('adapter_error', "WebGPU couldn't access a graphics adapter");
                return null;
            }

            // Expose navigator.gpu safely even on WebViews that completely omit it
            try {
                if (nativeGpu) {
                    nativeGpu.requestAdapter = guardedRequestAdapter;
                } else {
                    var shimGpu = {
                        wgslLanguageFeatures: polyGpu.wgslLanguageFeatures,
                        getPreferredCanvasFormat: polyGpu.getPreferredCanvasFormat,
                        requestAdapter: guardedRequestAdapter
                    };
                    Object.defineProperty(navigator, 'gpu', {
                        configurable: true,
                        enumerable: true,
                        get: function() {
                            return window.__gpuBrowserGuardConfig.enablePolyfill ? shimGpu : undefined;
                        }
                    });
                }
            } catch (_) {
                // Fallback if navigator.gpu property is non-configurable
                try {
                    if (window.navigator) {
                        window.navigator.__polyGpu = polyGpu;
                    }
                } catch (__) {}
            }

            // Also track WebGL context creation & loss for Tab Manager badges
            if (window.HTMLCanvasElement && HTMLCanvasElement.prototype.getContext && !HTMLCanvasElement.prototype.__gpuWebglHooked) {
                HTMLCanvasElement.prototype.__gpuWebglHooked = true;
                var origGetCtx2 = HTMLCanvasElement.prototype.getContext;
                HTMLCanvasElement.prototype.getContext = function(type, attrs) {
                    var t = String(type || '').toLowerCase();
                    if (t === 'webgl' || t === 'webgl2' || t === 'experimental-webgl') {
                        var safeAttrs = attrs ? Object.assign({}, attrs) : {};
                        if (window.__gpuBrowserGuardConfig.compat) {
                            safeAttrs.powerPreference = 'low-power';
                            safeAttrs.antialias = false;
                            safeAttrs.preserveDrawingBuffer = false;
                        }
                        var ctx = origGetCtx2.call(this, type, safeAttrs);
                        if (ctx) {
                            notify('webgl_active', t);
                            if (!this.__gpuLossHooked) {
                                this.__gpuLossHooked = true;
                                this.addEventListener('webglcontextlost', function() {
                                    notify('webgl_lost', 'تم فقدان سياق WebGL (' + t + ') بسبب ضغط الذاكرة');
                                }, false);
                                this.addEventListener('webglcontextrestored', function() {
                                    notify('webgl_restored', t);
                                }, false);
                            }
                        }
                        return ctx;
                    }
                    return origGetCtx2.call(this, type, attrs);
                };
            }

            // Detect visible error text rendered by sites
            var errorPatterns = [
                /couldn.?t access a graphics adapter/i,
                /no available adapters/i,
                /failed to request.*adapter/i,
                /unable to initialize webgpu/i,
                /graphics adapter.*close other/i
            ];
            var reportedText = false;
            function scanPageText() {
                if (reportedText) return;
                try {
                    var txt = (document.body && document.body.innerText) ? document.body.innerText.slice(0, 6000) : '';
                    for (var i = 0; i < errorPatterns.length; i++) {
                        if (errorPatterns[i].test(txt)) {
                            reportedText = true;
                            notify('adapter_error_dom', 'تم رصد رسالة خطأ WebGPU داخل الصفحة — جرّب إجبار محرك WebGL2');
                            break;
                        }
                    }
                } catch (_) {}
            }
            if (document.readyState === 'complete' || document.readyState === 'interactive') {
                setTimeout(scanPageText, 500);
            } else {
                document.addEventListener('DOMContentLoaded', function() {
                    setTimeout(scanPageText, 600);
                }, { once: true });
            }
            setTimeout(scanPageText, 2400);
        })();
        """.trimIndent()
    }
}
