# Slingshot vs Zombies — MVP

Kotlin va Jetpack Compose Canvas asosida yozilgan 2D arcade prototip. Tashqi game engine kerak emas: MVP fizikasi va collision qoidalari alohida, JVM'da testlanadigan `GameEngine` ichida ishlaydi. Professional WebP assetlar project ichida saqlanadi va frame loop HUD recomposition'idan ajratilgan.

## MVP imkoniyatlari

- Majburiy landscape va fullscreen rejim
- Drag/release rogatka boshqaruvi, 142dp maksimal tortish masofasi
- 22 nuqtali, fizikaga aynan mos parabolik trajectory preview
- Gravity asosidagi tosh fizikasi
- Canvas-only frame invalidation va silliq yurish animatsiyasi
- Hand-painted fon, rogatka va shaffof zombi WebP sprite'lari
- Har 3 soniyada zombi spawn bo‘lishi
- Headshot: zombi darhol o‘ladi, +20 ball
- Body hit: 50 damage va 30dp knockback; ikkinchi zarbada +10 ball
- Zombi bazaga yetgach har soniyada 10 HP damage
- Game Over va to‘liq Restart

## Arxitektura

```text
MainActivity
└── GameScreen (Compose UI, Canvas, touch, 60 FPS frame loop)
    └── GameEngine (state, physics, spawn, collision, score)
```

- `app/src/main/java/dev/samandar/arcadegame/game/GameEngine.kt` — Android UI'dan mustaqil o‘yin qoidalari.
- `app/src/main/java/dev/samandar/arcadegame/game/GameScreen.kt` — rendering, HUD va touch input.
- `app/src/test/java/dev/samandar/arcadegame/game/GameEngineTest.kt` — headshot, body hit, aim clamp, attack va restart testlari.

## Ishga tushirish

Android Studio'da loyihani oching, Gradle Sync tugashini kuting va landscape emulator yoki USB debugging yoqilgan telefonni tanlab **Run** bosing.

Terminal orqali:

```bash
./gradlew testDebugUnitTest assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.samandar.arcadegame/.MainActivity
```

Tayyor debug APK: `app/build/outputs/apk/debug/app-debug.apk`.
