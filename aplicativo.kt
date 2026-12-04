package com.example.controle_esp32

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import java.io.IOException
import java.io.OutputStream
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {

    private var btSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private val btExecutor = Executors.newSingleThreadExecutor() // Fila dedicada para não travar a UI
    private val sppUUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val nomeDispositivo = "Carrinho_ESP32"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mantém a tela sempre acesa e travada na horizontal (estilo controle)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

        pedirPermissoes()

        setContent {
            var conectado by remember { mutableStateOf(false) }

            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF121212)
                ) {
                    ArenaControllerUI(
                        conectado = conectado,
                        onConectar = {
                            conectarESP32 { status -> conectado = status }
                        },
                        onEnviarComando = { cmd ->
                            enviarComandoAsync(cmd) { perdeuConexao ->
                                if (perdeuConexao) conectado = false
                            }
                        }
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun conectarESP32(atualizarStatus: (Boolean) -> Unit) {
        val btManager = getSystemService(BluetoothManager::class.java)
        val btAdapter: BluetoothAdapter? = btManager?.adapter

        if (btAdapter == null || !btAdapter.isEnabled) {
            Toast.makeText(this, "Ligue o Bluetooth do celular!", Toast.LENGTH_SHORT).show()
            return
        }

        if (!temPermissaoBluetooth()) {
            pedirPermissoes()
            Toast.makeText(this, "Conceda a permissão de Bluetooth e tente novamente.", Toast.LENGTH_SHORT).show()
            return
        }

        val device = btAdapter.bondedDevices.find { it.name == nomeDispositivo }
        if (device == null) {
            Toast.makeText(this, "Pareie com '$nomeDispositivo' nas configurações do Android!", Toast.LENGTH_LONG).show()
            return
        }

        btExecutor.execute {
            try {
                btSocket?.close()
                btSocket = device.createRfcommSocketToServiceRecord(sppUUID)
                btSocket?.connect()
                outputStream = btSocket?.outputStream

                runOnUiThread {
                    atualizarStatus(true)
                    Toast.makeText(this, "PRONTO PARA COMBATE!", Toast.LENGTH_SHORT).show()
                }
            } catch (e: IOException) {
                runOnUiThread {
                    atualizarStatus(false)
                    Toast.makeText(this, "Falha na conexão com o robô", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun enviarComandoAsync(cmd: Char, onErroConexao: (Boolean) -> Unit) {
        val stream = outputStream ?: return
        btExecutor.execute {
            try {
                stream.write(cmd.code)
                stream.flush()
            } catch (_: IOException) {
                outputStream = null
                runOnUiThread { onErroConexao(true) }
            }
        }
    }

    private fun temPermissaoBluetooth(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun pedirPermissoes() {
        val permissoes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        ActivityCompat.requestPermissions(this, permissoes, 1)
    }

    override fun onDestroy() {
        super.onDestroy()
        btExecutor.shutdownNow()
        try { btSocket?.close() } catch (_: IOException) { }
    }
}

@Composable
fun ArenaControllerUI(
    conectado: Boolean,
    onConectar: () -> Unit,
    onEnviarComando: (Char) -> Unit
) {
    var ultimoComando by remember { mutableStateOf("S") }

    val despachar: (Char) -> Unit = { cmd ->
        ultimoComando = cmd.toString()
        onEnviarComando(cmd)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        // BARRA SUPERIOR: Status, Telemetria de Comando e Botão Conectar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .background(
                            color = if (conectado) Color(0xFF00E676) else Color(0xFFFF1744),
                            shape = CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (conectado) "ESP32 CONECTADO" else "DESCONECTADO",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Text(
                    text = "CMD: [$ultimoComando]",
                    color = Color(0xFF90CAF9),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }

            Button(
                onClick = onConectar,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (conectado) Color(0xFF2E7D32) else Color(0xFF1976D2)
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                modifier = Modifier.height(36.dp)
            ) {
                Text(
                    text = if (conectado) "RECONECTAR" else "CONECTAR ROBÔ",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ÁREA PRINCIPAL (3 Colunas estilo Gamepad)
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // COLUNA ESQUERDA: Aceleração
            Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BotaoTaticoSegurar(
                    titulo = "FRENTE",
                    subtitulo = "Acelerar",
                    comando = 'F',
                    cor = Color(0xFF2979FF),
                    onEnviarComando = despachar,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                BotaoTaticoSegurar(
                    titulo = "RÉ",
                    subtitulo = "Recuar",
                    comando = 'B',
                    cor = Color(0xFF455A64),
                    onEnviarComando = despachar,
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // COLUNA CENTRAL: Presets de Combate e Parada
            Column(
                modifier = Modifier.weight(1.4f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotaoTaticoSegurar(
                    titulo = "⚡ TURBO / INVESTIDA",
                    subtitulo = "Segure p/ 100% potência",
                    comando = 'T',
                    cor = Color(0xFFFF6D00),
                    onEnviarComando = despachar,
                    modifier = Modifier.weight(1.1f).fillMaxWidth()
                )

                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotaoPreset(
                        texto = "FLANQUEAR\n(Pegar Costas)",
                        comando = 'D',
                        cor = Color(0xFF6A1B9A),
                        onEnviarComando = despachar,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    BotaoPreset(
                        texto = "CÍRCULO\nPEQUENO",
                        comando = 'C',
                        cor = Color(0xFF00838F),
                        onEnviarComando = despachar,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }

                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BotaoPreset(
                        texto = "GIRAR\n90°",
                        comando = 'G',
                        cor = Color(0xFF37474F),
                        onEnviarComando = despachar,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    BotaoPreset(
                        texto = "MEIA-VOLTA\n180°",
                        comando = 'U',
                        cor = Color(0xFF37474F),
                        onEnviarComando = despachar,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }

                Button(
                    onClick = { despachar('S') },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD50000)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text("FREIO TOTAL (PARAR)", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = Color.White)
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // COLUNA DIREITA: Direção
            Row(
                modifier = Modifier.weight(1.2f).fillMaxHeight(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BotaoTaticoSegurar(
                    titulo = "◀ ESQ",
                    subtitulo = "Girar",
                    comando = 'L',
                    cor = Color(0xFF2979FF),
                    onEnviarComando = despachar,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
                BotaoTaticoSegurar(
                    titulo = "DIR ▶",
                    subtitulo = "Girar",
                    comando = 'R',
                    cor = Color(0xFF2979FF),
                    onEnviarComando = despachar,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                )
            }
        }
    }
}

@Composable
fun BotaoTaticoSegurar(
    titulo: String,
    subtitulo: String,
    comando: Char,
    cor: Color,
    onEnviarComando: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressionado by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    var jaFoiPressionado by remember { mutableStateOf(false) }

    LaunchedEffect(pressionado) {
        if (pressionado) {
            jaFoiPressionado = true
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onEnviarComando(comando)
        } else if (jaFoiPressionado) {
            // Só envia 'S' quando o usuário realmente solta o dedo após apertar
            onEnviarComando('S')
        }
    }

    Button(
        onClick = {},
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressionado) cor.copy(alpha = 0.6f) else cor
        ),
        modifier = modifier
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(titulo, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, textAlign = TextAlign.Center)
            Text(subtitulo, fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
        }
    }
}

@Composable
fun BotaoPreset(
    texto: String,
    comando: Char,
    cor: Color,
    onEnviarComando: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current

    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onEnviarComando(comando)
        },
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = cor),
        contentPadding = PaddingValues(4.dp),
        modifier = modifier
    ) {
        Text(
            text = texto,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center,
            lineHeight = 14.sp
        )
    }
}