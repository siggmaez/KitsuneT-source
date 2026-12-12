libmargyhook.so: native/margyhook (MargyT) linked with

- LSPlant, LGPL-3.0, https://github.com/JingMatrix/LSPlant at e3a2903 (fork of LSPosed/LSPlant)
- ShadowHook is not linked in: the one TikTok ships (libshadowhook.so) is used at run time, in multi mode
- xDL, MIT, from the ShadowHook source tree

Rebuild with native/margyhook/build.sh (LSPlant needs clang 23 or NDK 30, the glue uses NDK 28).
