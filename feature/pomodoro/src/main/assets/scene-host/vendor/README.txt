Refract — bundled local web runtimes for immersive scenes
==========================================================

These files are loaded only from app-private assets through WebViewAssetLoader (no remote URLs):

- pixi.min.js — PixiJS 6.5.10 (MIT), https://unpkg.com/pixi.js@6.5.10/dist/browser/pixi.min.js
- live2d.cubism4.min.js — pixi-live2d-display 0.4.0 Cubism 4 build (MIT),
  https://unpkg.com/pixi-live2d-display@0.4.0/dist/cubism4.min.js
- live2dcubismcore.min.js — Live2D Cubism Core for Web (C) Live2D Inc.,
  https://cubism.live2d.com/sdk-web/cubismcore/live2dcubismcore.min.js
  Redistributable Code under the Live2D Proprietary Software License Agreement:
  https://www.live2d.com/eula/live2d-proprietary-software-license-agreement_en.html
  If you redistribute this app, review Live2D's current license terms for your use.
- spine-player.min.js / spine-player.min.css — @esotericsoftware/spine-player 4.2.121 (Spine Runtimes License),
  https://unpkg.com/@esotericsoftware/spine-player@4.2.121/
  Spine Runtimes are provided under the Spine Runtimes License; you need a valid Spine Editor license
  to use the Spine Runtimes in your application. See https://esotericsoftware.com/spine-runtimes-license

User-imported models, animations, atlases and videos remain on the device under filesDir/scenes and
are never uploaded by Refract.
