(function () {
    'use strict';

    var bridge = window.RefractBridge || {
        ready: function () { console.log('RefractBridge.ready'); },
        error: function (message) { console.error('RefractBridge.error: ' + message); }
    };

    var settled = false;

    function reportError(message) {
        if (settled) return;
        settled = true;
        var text = String(message == null ? '场景加载失败' : message);
        try { bridge.error(text); } catch (e) { console.error(text); }
    }

    function markReady() {
        if (settled) return;
        settled = true;
        try { bridge.ready(); } catch (e) { console.error(e); }
    }

    window.addEventListener('error', function (event) {
        reportError(event && event.message ? event.message : '脚本运行错误');
    });
    window.addEventListener('unhandledrejection', function (event) {
        var reason = event && event.reason;
        reportError(reason && reason.message ? reason.message : (reason || '异步加载失败'));
    });

    var params = new URLSearchParams(window.location.search);
    var kind = params.get('kind') || '';
    var scene = params.get('scene') || '';
    var entry = params.get('entry') || '';
    var atlas = params.get('atlas') || '';

    function assetUrl(relative) {
        var encoded = String(relative || '').split('/').filter(function (part) {
            return part.length > 0 && part !== '.' && part !== '..';
        }).map(encodeURIComponent).join('/');
        return '/scenes/' + encodeURIComponent(scene) + '/' + encoded;
    }

    window.RefractScene = {
        playMotion: function (group) {
            try {
                if (window.__refractLive2d && group) {
                    window.__refractLive2d.motion(group);
                }
                if (window.__refractSpine && group) {
                    var skeleton = window.__refractSpine.skeleton;
                    if (skeleton && skeleton.data && skeleton.data.findAnimation(group)) {
                        window.__refractSpine.setAnimation(group);
                        window.__refractSpine.play();
                    }
                }
            } catch (e) {
                console.warn('playMotion failed', e);
            }
        },
        setMotion: function (mode) {
            try {
                if (window.__refractSpine) {
                    if (mode === 'OFF') window.__refractSpine.pause();
                    else window.__refractSpine.play();
                }
            } catch (e) { /* ignore */ }
        }
    };

    // ------------------------------------------------------------------ Live2D

    async function bootLive2D() {
        if (!entry) {
            reportError('缺少 Live2D 模型清单');
            return;
        }
        if (!window.PIXI) {
            reportError('PIXI 运行时缺失，无法渲染 Live2D');
            return;
        }
        if (!window.Live2DCubismCore) {
            reportError('Live2D Cubism Core 缺失，仅支持 Cubism 3/4 模型');
            return;
        }
        if (!PIXI.live2d || !PIXI.live2d.Live2DModel) {
            reportError('Live2D 运行时未正确加载（需要 Cubism 3/4 核心与插件）');
            return;
        }

        var canvas = document.getElementById('live2d-canvas');
        canvas.style.display = 'block';

        var app = new PIXI.Application({
            view: canvas,
            width: window.innerWidth || 1,
            height: window.innerHeight || 1,
            backgroundAlpha: 0,
            antialias: true,
            autoDensity: true,
            resolution: Math.min(window.devicePixelRatio || 1, 2),
            preserveDrawingBuffer: true
        });
        try { app.renderer.backgroundAlpha = 0; } catch (e) { /* ignore */ }

        var model = await PIXI.live2d.Live2DModel.from(assetUrl(entry), {
            autoInteract: false,
            autoUpdate: true
        });
        if (!model) {
            reportError('Live2D 模型为空');
            return;
        }
        app.stage.addChild(model);
        window.__refractLive2d = model;

        var layout = function () {
            try {
                var vw = app.renderer.screen.width || window.innerWidth || 1;
                var vh = app.renderer.screen.height || window.innerHeight || 1;
                var iw = (model.internalModel && model.internalModel.width) || model.width || 1;
                var ih = (model.internalModel && model.internalModel.height) || model.height || 1;
                var scale = Math.min(vw / iw, vh / ih) * 0.94;
                model.scale.set(scale);
                model.x = (vw - iw * scale) / 2;
                model.y = (vh - ih * scale) / 2 + vh * 0.02;
            } catch (e) { /* keep default placement */ }
        };
        layout();

        window.addEventListener('resize', function () {
            try {
                app.renderer.resize(window.innerWidth || 1, window.innerHeight || 1);
                layout();
            } catch (e) { /* ignore */ }
        });

        // Trigger an idle motion if the model defines one under a common group name.
        try {
            if (model.motion) {
                model.motion('Idle');
                model.motion('idle');
            }
        } catch (e) { /* models without idle groups are fine */ }

        app.ticker.add(function () { /* rendering is driven by PIXI's shared ticker */ });
        try { app.render(); } catch (e) { /* ignore */ }
        setTimeout(markReady, 160);
    }

    // ------------------------------------------------------------------ Spine

    function bootSpine() {
        if (!entry || !atlas) {
            reportError('缺少 Spine 骨骼或图集清单');
            return;
        }
        var spineNs = window.spine;
        if (!spineNs || !spineNs.SpinePlayer) {
            reportError('Spine 运行时缺失，无法渲染 Spine 场景');
            return;
        }
        var host = document.getElementById('spine-host');
        host.style.display = 'block';

        var skeletonUrl = assetUrl(entry);
        var atlasUrl = assetUrl(atlas);
        var isBinary = /\.skel$/i.test(entry);
        var options = {
            atlasUrl: atlasUrl,
            showControls: false,
            alpha: true,
            backgroundColor: '#00000000',
            fullScreenBackgroundColor: '#00000000',
            premultipliedAlpha: true,
            preserveDrawingBuffer: true,
            success: function (player) {
                window.__refractSpine = player;
                try {
                    var animations = (player.skeleton && player.skeleton.data && player.skeleton.data.animations) || [];
                    if (animations.length > 0) {
                        var preferred = null;
                        for (var i = 0; i < animations.length; i++) {
                            if (/idle/i.test(animations[i].name)) { preferred = animations[i]; break; }
                        }
                        var chosen = preferred || animations[0];
                        player.setAnimation(chosen.name);
                        player.play();
                    }
                } catch (e) {
                    console.warn('Spine autoplay failed', e);
                }
                setTimeout(markReady, 120);
            },
            error: function (player, reason) {
                reportError('Spine 场景无法播放：' + (reason || '请确认资源为 Spine 4.2 且文件完整'));
            }
        };
        if (isBinary) {
            options.skelUrl = skeletonUrl;
        } else {
            options.jsonUrl = skeletonUrl;
        }
        try {
            new spineNs.SpinePlayer(host, options);
        } catch (e) {
            reportError('Spine 播放器初始化失败：' + (e && e.message ? e.message : e));
            return;
        }
        setTimeout(function () {
            if (!settled) reportError('Spine 场景加载超时，请检查资源版本与文件完整性');
        }, 12000);
    }

    if (kind === 'live2d') {
        bootLive2D().catch(function (e) {
            reportError('Live2D 加载失败：' + (e && e.message ? e.message : e));
        });
    } else if (kind === 'spine') {
        try {
            bootSpine();
        } catch (e) {
            reportError('Spine 加载失败：' + (e && e.message ? e.message : e));
        }
    } else {
        reportError('未知的场景类型：' + kind);
    }
})();
