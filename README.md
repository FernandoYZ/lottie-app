# Lottie

App Android para registrar el ciclo menstrual. Todo se guarda en el teléfono: sin cuentas y sin servidor. Solo se conecta a internet una vez al mes para buscar versiones nuevas en GitHub, sin enviar datos personales, y se puede desactivar.

## Qué hace

- Registro de menstruaciones desde el calendario.
- Estimación de la próxima menstruación, la ventana fértil y las fases del ciclo para los próximos 12 meses.
- Registro diario: flujo, estado de ánimo, síntomas, flujo vaginal, digestión, sexo, pruebas de embarazo y ovulación, agua, peso, temperatura basal y notas.
- Historial con la duración media del ciclo y de la menstruación.
- Recordatorios locales.
- Aviso cuando hay una versión nueva.
- Bloqueo con la huella o el PIN del teléfono, y opción para borrar todos los datos.

Las estimaciones son orientativas: no son un diagnóstico ni un método anticonceptivo.

## Requisitos

- Android 8.0 (API 26) o superior.
- Android Studio con JDK 17 o superior.

## Compilar

```bash
./gradlew assembleDebug        # genera el APK de depuración
./gradlew installDebug         # lo instala en un teléfono conectado
./gradlew testDebugUnitTest    # pruebas unitarias
```

## Tecnologías

Kotlin, Jetpack Compose (Material 3), Room, DataStore, WorkManager y androidx.biometric.

## Licencia

Copyright (C) 2026 Fernando Yovera

El código de Lottie es software libre bajo la [GNU GPL, versión 3](LICENSE) (`GPL-3.0-only`): puedes usarlo, modificarlo y distribuirlo, pero si distribuyes una versión modificada debes ofrecer su código con la misma licencia. Se ofrece sin ninguna garantía.

Estos recursos conservan su propia licencia:

- Íconos Solar, de 480 Design: [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), convertidos al formato vectorial de Android.
- Tipografías Fraunces (The Fraunces Project Authors) y Nunito (The Nunito Project Authors): [SIL Open Font License 1.1](https://openfontlicense.org).
