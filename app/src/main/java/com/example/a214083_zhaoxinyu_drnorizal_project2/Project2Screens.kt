package com.example.a214083_zhaoxinyu_drnorizal_project2

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.sqrt

// ==========================================
// Screen 6: Live Dictionary (Web API -> Room / Cloud)
// ==========================================
@Composable
fun DictionaryScreen(
    viewModel: LearnSphereViewModel,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val apiResult by viewModel.dictionaryResult.collectAsState()
    val isLoading by viewModel.isApiLoading.collectAsState()
    val apiError by viewModel.apiError.collectAsState()
    val statusMsg by viewModel.cloudStatus.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Live Dictionary (Web API)",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) { Text("Back") }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Enter English word (e.g. education)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Button(
            onClick = { if (query.isNotBlank()) viewModel.searchWordOnline(query.trim()) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Fetch Live Definition")
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        apiError?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }

        statusMsg?.let {
            Text(text = it, color = MaterialTheme.colorScheme.primary)
        }

        apiResult?.let { entry ->
            val firstMeaning = entry.meanings.firstOrNull()
            val firstDef = firstMeaning?.definitions?.firstOrNull()?.definition
                ?: "No definition available."

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${entry.word}  ${entry.phonetic ?: ""}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Part of speech: ${firstMeaning?.partOfSpeech ?: "N/A"}",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(text = firstDef, style = MaterialTheme.typography.bodyMedium)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                viewModel.addCard(
                                    title = entry.word,
                                    subject = "Vocabulary",
                                    hours = 1,
                                    notes = firstDef
                                )
                                viewModel.setStatusMessage("Saved '${entry.word}' to local Room DB!")
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save Local")
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.shareCardToCloud(
                                    title = entry.word,
                                    subject = "Vocabulary",
                                    hours = 1,
                                    notes = firstDef
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Share Cloud")
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// Screen 7: Community Hub & Shake Sensor (Firebase + Accelerometer)
// ==========================================
@Composable
fun CommunitySensorScreen(
    viewModel: LearnSphereViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val communityCards by viewModel.communityCards.collectAsState()
    val localCards by viewModel.cardList.collectAsState()

    var accelX by remember { mutableStateOf(0f) }
    var accelY by remember { mutableStateOf(0f) }
    var accelZ by remember { mutableStateOf(0f) }
    var pickedCardTitle by remember { mutableStateOf("Shake phone to pick a random card!") }
    var pickedCardNotes by remember { mutableStateOf("Uses Android Accelerometer Sensor.") }
    var lastShakeTime by remember { mutableStateOf(0L) }

    // 硬件加速度传感器生命周期管理（进页面注册，出页面释放）
    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    accelX = it.values[0]
                    accelY = it.values[1]
                    accelZ = it.values[2]

                    val gForce = sqrt(
                        (accelX * accelX + accelY * accelY + accelZ * accelZ).toDouble()
                    ).toFloat() / SensorManager.GRAVITY_EARTH

                    val now = System.currentTimeMillis()
                    if (gForce > 1.8f && now - lastShakeTime > 1200) {
                        lastShakeTime = now
                        if (localCards.isNotEmpty()) {
                            val randomCard = localCards.random()
                            pickedCardTitle = "Random Study Card: ${randomCard.title}"
                            pickedCardNotes = "${randomCard.subject} • ${randomCard.notes}"
                        } else if (communityCards.isNotEmpty()) {
                            val randomCard = communityCards.random()
                            pickedCardTitle = "Community Card: ${randomCard.title}"
                            pickedCardNotes = randomCard.notes
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Community & Shake Sensor",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onBack) { Text("Back") }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Accelerometer Live Readings",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "X: ${"%.2f".format(accelX)}  |  Y: ${"%.2f".format(accelY)}  |  Z: ${"%.2f".format(accelZ)}",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(text = pickedCardTitle, fontWeight = FontWeight.SemiBold)
                Text(text = pickedCardNotes, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (localCards.isNotEmpty()) {
            Button(
                onClick = {
                    val latest = localCards.first()
                    viewModel.shareCardToCloud(
                        title = latest.title,
                        subject = latest.subject,
                        hours = latest.hours,
                        notes = latest.notes
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Share Latest Local Card to Firebase")
            }
        }

        Text(
            text = "Community Shared Cards (Firebase Firestore: ${communityCards.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(communityCards) { card ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${card.subject} • Shared by ${card.author}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(text = card.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}