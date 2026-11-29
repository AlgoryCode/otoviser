package com.otoviser.app.feature.provider

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.otoviser.app.core.format.Cities
import com.otoviser.app.core.ui.AppColors
import com.otoviser.app.core.ui.AppTextField
import com.otoviser.app.core.ui.ChoiceChip
import com.otoviser.app.core.ui.SelectField
import com.otoviser.app.feature.market.BusinessBody
import com.otoviser.app.feature.market.BusinessDto
import com.otoviser.app.feature.market.PriceDto
import com.otoviser.app.feature.market.ServiceCategory
import com.otoviser.app.feature.market.hhmm
import com.otoviser.app.feature.market.trShort
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalTime

/** Editable business details, shared by sign-up and the owner's profile screen. */
data class BusinessForm(
    val name: String = "",
    val phone: String = "",
    val city: String? = null,
    val district: String = "",
    val address: String = "",
    val description: String = "",
    val categories: Set<ServiceCategory> = emptySet(),
    val slotCapacity: Int = 1,
    val openingTime: LocalTime = LocalTime(9, 0),
    val closingTime: LocalTime = LocalTime(18, 0),
    val closedDays: Set<DayOfWeek> = setOf(DayOfWeek.SUNDAY),
    /** Typed price inputs per service, as text so a half-typed number survives. */
    val priceMin: Map<ServiceCategory, String> = emptyMap(),
    val priceMax: Map<ServiceCategory, String> = emptyMap(),
) {
    val hoursValid: Boolean get() = openingTime < closingTime && closedDays.size < 7
    val isValid: Boolean
        get() = name.isNotBlank() && phone.length >= 10 && city != null && district.isNotBlank() &&
            address.isNotBlank() && categories.isNotEmpty() && hoursValid

    fun toBody(includeCapacity: Boolean) = BusinessBody(
        name = name.trim(),
        description = description.trim().ifBlank { null },
        phone = phone.trim(),
        city = city.orEmpty(),
        district = district.trim(),
        address = address.trim(),
        categories = categories.sortedBy { it.ordinal },
        slotCapacity = if (includeCapacity) slotCapacity else null,
        prices = if (includeCapacity) {
            categories.sortedBy { it.ordinal }.mapNotNull { category ->
                val min = priceMin[category]?.toIntOrNull() ?: return@mapNotNull null
                PriceDto(category, min, priceMax[category]?.toIntOrNull()?.takeIf { it > min })
            }
        } else {
            null
        },
        openingTime = openingTime,
        closingTime = closingTime,
        closedDays = closedDays.sortedBy { it.ordinal },
    )

    companion object {
        fun from(business: BusinessDto) = BusinessForm(
            name = business.name,
            phone = business.phone,
            city = business.city,
            district = business.district,
            address = business.address,
            description = business.description.orEmpty(),
            categories = business.categories.toSet(),
            slotCapacity = business.slotCapacity,
            openingTime = business.openingTime,
            closingTime = business.closingTime,
            closedDays = business.closedDays.toSet(),
            priceMin = business.prices.associate { it.category to it.min.toString() },
            priceMax = business.prices.mapNotNull { p -> p.max?.let { p.category to it.toString() } }.toMap(),
        )
    }
}

/** Opening and closing choices, every half hour from 06:00 to 23:30. */
private val HourOptions: List<LocalTime> = (12..47).map { LocalTime(it / 2, (it % 2) * 30) }

/** Digits only, at most 11 (0 5xx xxx xx xx). */
fun phoneInput(value: String): String = value.filter(Char::isDigit).take(11)

@Composable
fun BusinessFormFields(form: BusinessForm, onChange: (BusinessForm) -> Unit, showCapacity: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(form.name, { onChange(form.copy(name = it.take(120))) }, "İşletme adı")
        AppTextField(
            value = form.phone,
            onValueChange = { onChange(form.copy(phone = phoneInput(it))) },
            label = "İşletme telefonu",
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
        )
        SelectField(
            label = "İl",
            selected = form.city,
            options = Cities,
            optionLabel = { it },
            onSelect = { onChange(form.copy(city = it)) },
        )
        AppTextField(form.district, { onChange(form.copy(district = it.take(60))) }, "İlçe")
        AppTextField(form.address, { onChange(form.copy(address = it.take(300))) }, "Açık adres", singleLine = false, minLines = 2)

        Text("Hizmet alanları", style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ServiceCategory.entries.forEach { category ->
                ChoiceChip(
                    label = category.label,
                    selected = category in form.categories,
                    onClick = {
                        val next = if (category in form.categories) form.categories - category else form.categories + category
                        onChange(form.copy(categories = next))
                    },
                )
            }
        }

        Text("Çalışma saatleri", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SelectField("Açılış", form.openingTime, HourOptions, { it.hhmm() }, { it?.let { t -> onChange(form.copy(openingTime = t)) } },
                modifier = Modifier.weight(1f))
            SelectField("Kapanış", form.closingTime, HourOptions, { it.hhmm() }, { it?.let { t -> onChange(form.copy(closingTime = t)) } },
                modifier = Modifier.weight(1f))
        }
        Text("Kapalı günler", color = AppColors.Muted, style = MaterialTheme.typography.bodyMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayOfWeek.entries.forEach { day ->
                ChoiceChip(day.trShort(), selected = day in form.closedDays, onClick = {
                    onChange(form.copy(closedDays = if (day in form.closedDays) form.closedDays - day else form.closedDays + day))
                })
            }
        }
        if (!form.hoursValid) {
            Text("Açılış kapanıştan önce olmalı ve en az bir gün açık kalmalı.", color = AppColors.Danger,
                style = MaterialTheme.typography.bodySmall)
        }

        if (showCapacity && form.categories.isNotEmpty()) {
            Text("Fiyatlar (isteğe bağlı)", style = MaterialTheme.typography.titleMedium)
            Text("En düşük ve en yüksek fiyatı girin; tek fiyat için yalnızca ilk alanı doldurun.", color = AppColors.Muted,
                style = MaterialTheme.typography.bodySmall)
            form.categories.sortedBy { it.ordinal }.forEach { category ->
                Text(category.label, style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(
                        value = form.priceMin[category].orEmpty(),
                        onValueChange = { onChange(form.copy(priceMin = form.priceMin + (category to it.filter(Char::isDigit).take(7)))) },
                        label = "En düşük", suffix = "₺",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    AppTextField(
                        value = form.priceMax[category].orEmpty(),
                        onValueChange = { onChange(form.copy(priceMax = form.priceMax + (category to it.filter(Char::isDigit).take(7)))) },
                        label = "En yüksek", suffix = "₺",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (showCapacity) {
            Text("Aynı saate alınabilecek araç sayısı", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..5).forEach { count ->
                    ChoiceChip(count.toString(), selected = form.slotCapacity == count, onClick = { onChange(form.copy(slotCapacity = count)) })
                }
            }
        }

        AppTextField(
            value = form.description,
            onValueChange = { onChange(form.copy(description = it.take(1000))) },
            label = "İşletme hakkında (isteğe bağlı)",
            singleLine = false,
            minLines = 3,
        )
        Text(
            "Randevular çalışma saatleriniz içinde 30 dakikalık saatlere verilir.",
            color = AppColors.Muted,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
