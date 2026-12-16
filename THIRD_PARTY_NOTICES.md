# Third-party notices

Orbit Browser includes or references the following third-party software and filter data. Their respective authors retain their copyrights and trademarks.

| Component | Use | License / attribution |
|---|---|---|
| [Brave adblock-rust](https://github.com/brave/adblock-rust) | Native network and cosmetic filtering engine | Mozilla Public License 2.0 (MPL-2.0) |
| [adblock-rs-kt-wrapper](https://github.com/mlm-games/adblock-rs-kt-wrapper) | Kotlin/JNI Android wrapper used by the app | MPL-2.0 |
| [Brave adblock-resources](https://github.com/brave/adblock-resources) | Scriptlet and redirect resources bundled in `app/src/main/assets/adblock/resources.json` | MPL-2.0 |
| [EasyList / EasyPrivacy](https://github.com/easylist/easylist) | Bundled filter data and auto-updated subscriptions | Dual-licensed under GPL-3.0-or-later or CC BY-SA 3.0-or-later. Attribute the source to the EasyList authors: https://easylist.to/ |
| [uBlock Origin filter assets](https://github.com/uBlockOrigin/uAssets) | Bundled core filter data | GPL-3.0 |
| [StevenBlack hosts](https://github.com/StevenBlack/hosts) | Bundled host-based fallback filter | MIT License; copyright Steven Black |

The bundled EasyList data is assembled from upstream EasyList repository files. The bundled uBlock filter data is copied from the upstream `uAssets/filters/filters.txt` source. The bundled hosts data is copied from StevenBlack's `hosts` file. These lists can change independently of Orbit's source code.

AndroidX, Jetpack Compose, Kotlin, and related Android libraries are distributed under their respective Apache License 2.0 and Kotlin license terms. See each dependency's upstream repository for its full license text.

This notice is informational and does not replace the full license texts or upstream attribution requirements. Consult each linked project for the authoritative terms.
