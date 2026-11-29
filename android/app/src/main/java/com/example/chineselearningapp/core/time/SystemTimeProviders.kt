package com.example.chineselearningapp.core.time

import com.example.chineselearningapp.domain.model.LocalDate
import com.example.chineselearningapp.domain.model.LocalDateProvider
import com.example.chineselearningapp.domain.model.TimeProvider
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SystemLocalDateProvider @Inject constructor() : LocalDateProvider {
    override fun today(): LocalDate {
        val cal = Calendar.getInstance()
        return LocalDate(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH) + 1,
            dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
        )
    }
}

@Singleton
class SystemTimeProvider @Inject constructor() : TimeProvider {
    override fun nowMillis(): Long = System.currentTimeMillis()
}
