package co.znxdnd.echotalk.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class CountryDialCode(
    val iso: String,
    val name: String,
    val dialCode: String
)

object CountryDialCodes {
    val ALL: List<CountryDialCode> = listOf(
        CountryDialCode("US", "United States / Canada", "+1"),
        CountryDialCode("GB", "United Kingdom", "+44"),
        CountryDialCode("IN", "India", "+91"),
        CountryDialCode("DE", "Germany", "+49"),
        CountryDialCode("FR", "France", "+33"),
        CountryDialCode("ES", "Spain", "+34"),
        CountryDialCode("IT", "Italy", "+39"),
        CountryDialCode("NL", "Netherlands", "+31"),
        CountryDialCode("SE", "Sweden", "+46"),
        CountryDialCode("PL", "Poland", "+48"),
        CountryDialCode("TR", "Turkey", "+90"),
        CountryDialCode("EG", "Egypt", "+20"),
        CountryDialCode("ZA", "South Africa", "+27"),
        CountryDialCode("NG", "Nigeria", "+234"),
        CountryDialCode("AE", "United Arab Emirates", "+971"),
        CountryDialCode("PK", "Pakistan", "+92"),
        CountryDialCode("BD", "Bangladesh", "+880"),
        CountryDialCode("SG", "Singapore", "+65"),
        CountryDialCode("ID", "Indonesia", "+62"),
        CountryDialCode("PH", "Philippines", "+63"),
        CountryDialCode("JP", "Japan", "+81"),
        CountryDialCode("KR", "South Korea", "+82"),
        CountryDialCode("AU", "Australia", "+61"),
        CountryDialCode("BR", "Brazil", "+55"),
        CountryDialCode("MX", "Mexico", "+52")
    )

    val DEFAULT: CountryDialCode = ALL.first()

    /**
     * Combines a selected dial code and raw user input into an E.164 phone number string.
     * If the user pasted a full international number beginning with `+`, it is kept as-is.
     */
    fun combineToE164(country: CountryDialCode, rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.startsWith("+")) {
            return buildString {
                append('+')
                trimmed.drop(1).filter { it.isDigit() }.forEach(::append)
            }
        }
        val nationalDigits = trimmed.filter { it.isDigit() }.trimStart('0')
        if (nationalDigits.isEmpty()) return ""
        return "${country.dialCode}$nationalDigits"
    }
}

@Composable
fun CountryCodeSelectorButton(
    selectedCountry: CountryDialCode,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .testTag("phone_auth_country_picker_button")
    ) {
        Text(
            text = "${selectedCountry.iso} ${selectedCountry.dialCode}",
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Icon(
            imageVector = Icons.Default.ArrowDropDown,
            contentDescription = "Select country code"
        )
    }
}

@Composable
fun CountryCodePickerDialog(
    selectedCountry: CountryDialCode,
    onSelect: (CountryDialCode) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) CountryDialCodes.ALL
        else CountryDialCodes.ALL.filter {
            it.name.lowercase().contains(q) ||
                it.iso.lowercase().contains(q) ||
                it.dialCode.contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select country code", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search country or code") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("country_picker_search_input")
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                ) {
                    items(filtered, key = { it.iso }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .clickable { onSelect(item) }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("country_option_${item.iso}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${item.name} (${item.iso})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (item.iso == selectedCountry.iso) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                fontWeight = if (item.iso == selectedCountry.iso) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = item.dialCode,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}
