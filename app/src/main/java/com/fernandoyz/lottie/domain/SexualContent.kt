package com.fernandoyz.lottie.domain

import com.fernandoyz.lottie.domain.model.DailyLog

/** The same day as shown with "Ocultar contenido sexual" on (SECURITY §5); the stored log is never changed. */
fun DailyLog.withoutSexualContent(): DailyLog = copy(sex = emptySet(), sexDrive = null)
