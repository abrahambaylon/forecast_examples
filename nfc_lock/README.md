# Candado NFC

Bloquea las apps que elijas y solo las vuelve a abrir cuando acercas el teléfono a un tag NFC. La idea es la de [Brick](https://getbrick.app), con un tag suelto en lugar del cubo: déjalo en otra habitación y tendrás que levantarte para desbloquear.

| | Android (`android/`) | iPhone (`ios/`) |
|---|---|---|
| Versión mínima | Android 8 | iOS 16 |
| Cómo bloquea | Un servicio de accesibilidad tapa la app al abrirse | Tiempo de uso (`FamilyControls` y `ManagedSettings`) |
| Usar el tag | Basta con acercarlo | Hay que abrir Candado y pulsar el botón |
| Qué necesitas para instalarla | Android Studio | Mac con Xcode y cuenta de desarrollador de Apple de pago |

Todo se guarda en el teléfono; ninguna de las dos apps usa internet.

## Qué tag comprar

Un **NTAG213** o **NTAG215**, en pegatina o llavero. Para pegarlo sobre metal tiene que ser de tipo *on-metal*. El mismo tag sirve para Android y iPhone: vincúlalo en cada uno.

No sirven las tarjetas bancarias ni otros móviles, porque suelen cambiar de identificador en cada lectura.

## Android

1. Abre la carpeta `android/` en Android Studio y pulsa **Run** con el teléfono conectado. Desde la terminal: `./gradlew installDebug`.
2. En la app, sigue los tres pasos: permiso, apps y tag.
3. Acerca el tag para cerrar y vuelve a acercarlo para abrir.

Si instalas el APK a mano en Android 13 o posterior, el permiso puede salir en gris. Ve a **Ajustes > Apps > Candado > ⋮ > Permitir ajustes restringidos** y vuelve a intentarlo.

Al vincular un tag vacío, Candado escribe en él un registro para que Android abra la app al acercarlo. Si el tag ya tenía contenido no lo toca; en ese caso, abre Candado antes de acercarlo.

## iPhone

1. Abre `ios/Candado.xcodeproj` en Xcode.
2. En **Signing & Capabilities**, elige tu equipo y cambia el *Bundle Identifier* (`app.candado.nfc`) por uno tuyo.
3. Ejecuta en un iPhone real. El simulador no lee NFC.
4. En la app, sigue los tres pasos: permiso, apps y tag.

Para usarla en tu iPhone basta con el permiso *Family Controls (Development)*, que Xcode gestiona con la cuenta de pago. Para publicarla en la App Store hay que pedir a Apple el permiso de distribución.

iOS limita a 50 las apps sueltas que se pueden bloquear a la vez. Si quieres más, elige categorías.

## Lo que conviene saber

- **Si pierdes el tag**, hay 5 aperturas de emergencia. No se recuperan.
- **Se puede saltar.** Desactivar el permiso en Ajustes o desinstalar la app quita el bloqueo. Ayuda a no abrir una app por impulso; no es un control parental.
- **Mientras está cerrado** no se puede cambiar la lista de apps ni el tag.
- **El tag se reconoce por su identificador**, que se puede clonar con el equipo adecuado.
- En Android no se ofrece bloquear Ajustes, el teléfono, el teclado ni la pantalla de inicio.

## Pruebas

Las reglas están en `LockState.kt` y `LockState.swift`, sin dependencias del sistema.

- Android: `./gradlew testDebugUnitTest`
- iPhone: **Product > Test** en Xcode
