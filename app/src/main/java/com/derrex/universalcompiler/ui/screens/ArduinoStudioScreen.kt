package com.derrex.universalcompiler.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.derrex.universalcompiler.data.model.ArduinoBoardProfile
import com.derrex.universalcompiler.ui.components.DrxGlassCard
import com.derrex.universalcompiler.ui.components.DrxSectionHeader
import com.derrex.universalcompiler.ui.components.DrxStatusPill
import com.derrex.universalcompiler.ui.theme.JetBrainsMonoFontFamily
import com.derrex.universalcompiler.ui.theme.LocalDrxColors
import com.derrex.universalcompiler.ui.viewmodel.ArduinoSimState
import kotlin.math.roundToInt

@Composable
fun ArduinoStudioScreen(
    sim: ArduinoSimState,
    activeSketchBytes: Int,
    onSelectBoard: (ArduinoBoardProfile) -> Unit,
    onSetBaud: (Int) -> Unit,
    onToggleSimulation: () -> Unit,
    onSetPotentiometer: (Int) -> Unit,
    onSetButtonPressed: (Boolean) -> Unit,
    onSetDhtSensor: (Float, Int) -> Unit,
    onSendSerial: (String) -> Unit,
    onClearSerial: () -> Unit,
    onSaveSerialLog: () -> Unit,
    onTogglePlotterPaused: () -> Unit,
    onClearPlotter: () -> Unit,
    onInstallLibrary: (String) -> Unit,
    onVerifyCompile: (String) -> Unit
) {
    val c = LocalDrxColors.current
    var activeTab by remember { mutableIntStateOf(0) } // 0=Breadboard Sim, 1=Serial Monitor, 2=Serial Plotter, 3=Libraries
    var serialInput by remember { mutableStateOf("") }
    var customLibInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bgDeep),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DrxSectionHeader(
                title = "DRX Arduino Studio",
                subtitle = "Board Manager, Serial Monitor, Plotter, Libraries & Virtual Breadboard",
                trailing = { DrxStatusPill("SIMULATION MODE", c.warning) }
            )
        }

        // Board & Port Config + Memory Estimate
        item {
            DrxGlassCard {
                Text("Board Profile (${sim.selectedBoard.fqbn})", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    text = "MCU: ${sim.selectedBoard.mcu} • Flash: ${sim.selectedBoard.flashKb} KB • SRAM: ${sim.selectedBoard.sramKb} KB • Pins: D${sim.selectedBoard.digitalPins}/A${sim.selectedBoard.analogPins}",
                    color = c.textSecondary,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ArduinoBoardProfile.entries.forEach { b ->
                        FilterChip(
                            selected = sim.selectedBoard == b,
                            onClick = { onSelectBoard(b) },
                            label = { Text(b.displayName, fontSize = 12.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                val estFlashKb = ((activeSketchBytes * 3.2f) / 1024f + 1.8f).coerceAtMost(sim.selectedBoard.flashKb.toFloat())
                val flashRatio = (estFlashKb / sim.selectedBoard.flashKb.toFloat()).coerceIn(0f, 1f)
                val estSramPct = ((sim.installedLibraries.size * 0.14f + 0.25f) / sim.selectedBoard.sramKb.toFloat()).coerceIn(0.02f, 0.95f)
                Text(
                    text = "Est. Flash: ${String.format("%.1f", estFlashKb)}/${sim.selectedBoard.flashKb} KB  •  Est. SRAM: ${(estSramPct * 100).roundToInt()}%",
                    color = c.info,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { flashRatio },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                    color = c.accent
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onVerifyCompile(sim.selectedBoard.fqbn) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                        modifier = Modifier.weight(1f).testTag("arduino_verify_btn")
                    ) {
                        Icon(Icons.Filled.Build, contentDescription = "Verify", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify / Compile", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onToggleSimulation,
                        modifier = Modifier.weight(1f).testTag("arduino_sim_toggle_btn")
                    ) {
                        Icon(
                            if (sim.simulationRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                            contentDescription = "Toggle Simulation",
                            tint = if (sim.simulationRunning) c.error else c.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (sim.simulationRunning) "Stop Sim" else "Run Sim", fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Note: Hardware upload requires a physical USB/serial bridge via DRX Build Worker. Breadboard widgets below operate strictly in SIMULATION MODE.",
                    color = c.warning,
                    fontSize = 11.sp
                )
            }
        }

        // Studio Sub-Tabs
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Virtual Breadboard", "Serial Monitor", "Serial Plotter", "Libraries").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = { activeTab = idx },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }
        }

        when (activeTab) {
            0 -> item {
                DrxGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Virtual Breadboard", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        DrxStatusPill("SIMULATION MODE", c.warning)
                    }
                    Spacer(Modifier.height(12.dp))

                    // LED + Buzzer + Push Button Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (sim.led13On) c.success else Color(0xFF232231))
                                    .border(2.dp, c.borderSubtle, CircleShape)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("LED D13", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(if (sim.buzzerActive) c.accent else Color(0xFF232231))
                                    .border(2.dp, c.borderSubtle, CircleShape)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text("Buzzer D8", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Button(
                            onClick = { onSetButtonPressed(!sim.buttonPressed) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (sim.buttonPressed) c.accent else c.bgElevated
                            )
                        ) {
                            Text(if (sim.buttonPressed) "BTN D2: LOW" else "BTN D2: HIGH", fontSize = 11.sp)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // 16x2 Virtual LCD Display
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF103326))
                            .border(2.dp, Color(0xFF265C47), RoundedCornerShape(10.dp))
                            .padding(12.dp)
                    ) {
                        Text("16x2 I2C LCD (SIMULATION)", color = Color(0xFF7CE8B9), fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)
                        Text(sim.lcdLine1, color = Color(0xFFA7F3D0), fontSize = 15.sp, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                        Text(sim.lcdLine2, color = Color(0xFFA7F3D0), fontSize = 14.sp, fontFamily = JetBrainsMonoFontFamily)
                    }

                    Spacer(Modifier.height(14.dp))

                    // Potentiometer + Servo Gauge
                    Text("Potentiometer A0: ${sim.potentiometerValue} / 1023  ->  Servo D9: ${sim.servoAngle}°", color = c.textPrimary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                    Slider(
                        value = sim.potentiometerValue.toFloat(),
                        onValueChange = { onSetPotentiometer(it.toInt()) },
                        valueRange = 0f..1023f
                    )

                    Spacer(Modifier.height(8.dp))

                    // DHT22 Temperature & Humidity Sensor Simulation
                    Text(
                        text = "DHT22 Sensor D4: ${String.format("%.1f", sim.dhtTempC)} °C  |  ${sim.dhtHumidityPct}% RH",
                        color = c.info,
                        fontSize = 12.sp,
                        fontFamily = JetBrainsMonoFontFamily
                    )
                    Slider(
                        value = sim.dhtTempC,
                        onValueChange = { onSetDhtSensor((it * 10f).roundToInt() / 10f, sim.dhtHumidityPct) },
                        valueRange = -10f..60f
                    )
                    Slider(
                        value = sim.dhtHumidityPct.toFloat(),
                        onValueChange = { onSetDhtSensor(sim.dhtTempC, it.toInt()) },
                        valueRange = 0f..100f
                    )
                }
            }

            1 -> item {
                DrxGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Serial Monitor (${sim.baudRate} baud)", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = onSaveSerialLog, modifier = Modifier.testTag("arduino_serial_save_btn")) {
                                Icon(Icons.Filled.Save, contentDescription = "Save Serial Log", tint = c.accent)
                            }
                            IconButton(onClick = onClearSerial, modifier = Modifier.testTag("arduino_serial_clear_btn")) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear Serial Monitor", tint = c.textSecondary)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(9600, 57600, 115200).forEach { baud ->
                            FilterChip(selected = sim.baudRate == baud, onClick = { onSetBaud(baud) }, label = { Text("$baud", fontSize = 11.sp) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.bgEditor)
                            .padding(10.dp)
                    ) {
                        if (sim.serialLines.isEmpty()) {
                            Text("[SIMULATION MODE] Serial buffer cleared.", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                        } else {
                            sim.serialLines.takeLast(12).forEach { line ->
                                Text(line, color = c.textPrimary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = serialInput,
                            onValueChange = { serialInput = it },
                            placeholder = { Text("Send serial command...", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = {
                            onSendSerial(serialInput)
                            serialInput = ""
                        }) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send Serial", tint = c.accent)
                        }
                    }
                }
            }

            2 -> item {
                DrxGlassCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Serial Plotter (Multi-Series)", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Series A (Violet): Analog A0 • Series B (Cyan): Wave Signal", color = c.textSecondary, fontSize = 11.sp)
                        }
                        Row {
                            IconButton(onClick = onTogglePlotterPaused, modifier = Modifier.testTag("arduino_plotter_pause_btn")) {
                                Icon(
                                    if (sim.plotterPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (sim.plotterPaused) "Resume Plotter" else "Pause Plotter",
                                    tint = c.accent
                                )
                            }
                            IconButton(onClick = onClearPlotter, modifier = Modifier.testTag("arduino_plotter_clear_btn")) {
                                Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear Plotter", tint = c.textSecondary)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bgEditor)
                            .padding(8.dp)
                    ) {
                        val gridColor = c.borderSubtle
                        for (i in 1..4) {
                            val y = size.height * (i / 5f)
                            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                        }

                        fun drawSeries(points: List<Float>, color: Color) {
                            if (points.size < 2) return
                            val path = Path()
                            val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                            points.forEachIndexed { idx, v ->
                                val x = idx * stepX
                                val y = size.height - (v.coerceIn(0f, 1f) * size.height)
                                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(path, color = color, style = Stroke(width = 4f))
                        }

                        drawSeries(sim.plotterSeriesA, c.accent)
                        drawSeries(sim.plotterSeriesB, c.info)
                    }
                }
            }

            else -> item {
                DrxGlassCard {
                    Text("Arduino Library Manager", color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Registered in DRXUniversal/Libraries/Arduino/", color = c.textSecondary, fontSize = 11.sp, fontFamily = JetBrainsMonoFontFamily)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customLibInput,
                            onValueChange = { customLibInput = it },
                            placeholder = { Text("Library name (e.g. FastLED)", fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (customLibInput.isNotBlank()) {
                                    onInstallLibrary(customLibInput)
                                    customLibInput = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent),
                            modifier = Modifier.testTag("arduino_install_lib_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Install Library", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add", fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Adafruit_NeoPixel", "ArduinoJson", "PubSubClient", "FastLED", "Wire").forEach { preset ->
                            SuggestionChip(
                                onClick = { onInstallLibrary(preset) },
                                label = { Text("+ $preset", fontSize = 11.sp) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Installed Libraries (${sim.installedLibraries.size})", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    sim.installedLibraries.forEach { lib ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lib, color = c.textPrimary, fontSize = 12.sp, fontFamily = JetBrainsMonoFontFamily)
                            DrxStatusPill("INSTALLED", c.success)
                        }
                    }
                }
            }
        }
    }
}
