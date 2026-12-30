package es.safephone.child

import androidx.compose.runtime.Composable

@Composable internal fun VariantPanel(home:Home,p:Policy) = Unit
internal fun applicable(flags:List<String>) = flags
internal fun requireAllApps() = true
internal fun requireSecureLock() = true
