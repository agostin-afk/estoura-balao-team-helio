#include "BluetoothSerial.h"

#if !defined(CONFIG_BT_ENABLED) || !defined(CONFIG_BLUEDROID_ENABLED)
#error Bluetooth não está habilitado! Verifique a placa selecionada (ESP32 Dev Module).
#endif

BluetoothSerial SerialBT;

// Mapeamento de pinos (idêntico à montagem física)
const int PINO_IN1 = 25; // Motor Esquerdo - Frente
const int PINO_IN2 = 26; // Motor Esquerdo - Ré
const int PINO_IN3 = 27; // Motor Direito - Frente
const int PINO_IN4 = 33; // Motor Direito - Ré

// Configurações de PWM (ESP32 Arduino Core 3.x)
const int FREQ_PWM = 1000;
const int RES_PWM = 8; // 0 a 255

int velocidadeAtual = 0;
int velocidadeAlvo = 0;
char comandoAtual = 'S';

unsigned long ultimoPassoRampa = 0;
const int INTERVALO_RAMPA_MS = 10;
const int PASSO_PWM = 15;

// Controle de tempo para os presets automáticos (D, C, G, U)
bool executandoPreset = false;
unsigned long fimPresetMs = 0;

void setup() {
  // 1. TRAVA IMEDIATA DOS MOTORES NO BOOT (Evita andar sozinho ao ligar)
  pinMode(PINO_IN1, OUTPUT);
  pinMode(PINO_IN2, OUTPUT);
  pinMode(PINO_IN3, OUTPUT);
  pinMode(PINO_IN4, OUTPUT);
  digitalWrite(PINO_IN1, LOW);
  digitalWrite(PINO_IN2, LOW);
  digitalWrite(PINO_IN3, LOW);
  digitalWrite(PINO_IN4, LOW);

  // 2. Configura PWM e garante duty cycle 0
  ledcAttach(PINO_IN1, FREQ_PWM, RES_PWM);
  ledcAttach(PINO_IN2, FREQ_PWM, RES_PWM);
  ledcAttach(PINO_IN3, FREQ_PWM, RES_PWM);
  ledcAttach(PINO_IN4, FREQ_PWM, RES_PWM);
  pararMotores();

  Serial.begin(115200);
  delay(300); // Aguarda estabilização da alimentação antes de ligar o rádio BT

  // 3. Inicia Bluetooth Clássico com nome exato esperado pelo App
  if (!SerialBT.begin("Carrinho_ESP32")) {
    Serial.println("ERRO critico ao iniciar Bluetooth!");
  } else {
    Serial.println("Bluetooth 'Carrinho_ESP32' pronto! Aguardando comandos do App...");
  }
}

void loop() {
  // Verifica se algum preset temporizado (G, U, D, C) terminou o tempo
  if (executandoPreset && millis() >= fimPresetMs) {
    executandoPreset = false;
    comandoAtual = 'S';
    velocidadeAlvo = 0;
    velocidadeAtual = 0;
    pararMotores();
    Serial.println("Preset concluido -> PARADO");
  }

  // Lê comandos vindos do App (Bluetooth) OU do Cabo USB (Serial)
  char cmd = 0;
  if (SerialBT.available() > 0) {
    cmd = toupper((char)SerialBT.read());
  } else if (Serial.available() > 0) {
    cmd = toupper((char)Serial.read());
  }

  if (cmd != 0) {
    processarComando(cmd);
  }

  // Rampa suave de aceleração
  if (comandoAtual != 'S' && millis() - ultimoPassoRampa >= INTERVALO_RAMPA_MS) {
    ultimoPassoRampa = millis();
    if (velocidadeAtual < velocidadeAlvo) {
      velocidadeAtual += PASSO_PWM;
      if (velocidadeAtual > velocidadeAlvo) velocidadeAtual = velocidadeAlvo;
    }
    aplicarMovimento(comandoAtual, velocidadeAtual);
  }
}

void processarComando(char cmd) {
  // Ignora quebras de linha (\r, \n) ou espaços
  if (cmd == '\n' || cmd == '\r' || cmd == ' ') return;

  // Qualquer novo comando cancela preset em andamento
  executandoPreset = false;

  if (cmd != comandoAtual) {
    velocidadeAtual = 0;
  }

  switch (cmd) {
    case 'F': // Frente
      comandoAtual = 'F';
      velocidadeAlvo = 185;
      Serial.println("BT -> FRENTE");
      break;

    case 'T': // Turbo (100%)
      comandoAtual = 'T';
      velocidadeAlvo = 255;
      Serial.println("BT -> TURBO");
      break;

    case 'B': // Ré
      comandoAtual = 'B';
      velocidadeAlvo = 185;
      Serial.println("BT -> RE");
      break;

    case 'L': // Girar Esquerda no eixo
      comandoAtual = 'L';
      velocidadeAlvo = 170;
      Serial.println("BT -> ESQUERDA");
      break;

    case 'R': // Girar Direita no eixo
      comandoAtual = 'R';
      velocidadeAlvo = 170;
      Serial.println("BT -> DIREITA");
      break;

    case 'G': // Preset: Girar 90 graus (ajuste o tempo em ms conforme o piso)
      comandoAtual = 'R';
      velocidadeAtual = 180;
      velocidadeAlvo = 180;
      executandoPreset = true;
      fimPresetMs = millis() + 280;
      Serial.println("BT -> PRESET GIRAR 90");
      break;

    case 'U': // Preset: Meia-volta 180 graus
      comandoAtual = 'R';
      velocidadeAtual = 190;
      velocidadeAlvo = 190;
      executandoPreset = true;
      fimPresetMs = millis() + 550;
      Serial.println("BT -> PRESET MEIA-VOLTA 180");
      break;

    case 'D': // Preset: Flanquear (curva aberta rápida)
      comandoAtual = 'D';
      velocidadeAtual = 210;
      velocidadeAlvo = 210;
      executandoPreset = true;
      fimPresetMs = millis() + 650;
      Serial.println("BT -> PRESET FLANQUEAR");
      break;

    case 'C': // Preset: Círculo pequeno contínuo
      comandoAtual = 'C';
      velocidadeAlvo = 190;
      Serial.println("BT -> PRESET CIRCULO");
      break;

    case 'S': // Parar
    default:
      comandoAtual = 'S';
      velocidadeAlvo = 0;
      velocidadeAtual = 0;
      pararMotores();
      Serial.println("BT -> PARAR");
      break;
  }
}

void aplicarMovimento(char dir, int pwm) {
  switch (dir) {
    case 'F':
    case 'T':
      ledcWrite(PINO_IN1, pwm);
      ledcWrite(PINO_IN2, 0);
      ledcWrite(PINO_IN3, pwm);
      ledcWrite(PINO_IN4, 0);
      break;

    case 'B':
      ledcWrite(PINO_IN1, 0);
      ledcWrite(PINO_IN2, pwm);
      ledcWrite(PINO_IN3, 0);
      ledcWrite(PINO_IN4, pwm);
      break;

    case 'L':
      ledcWrite(PINO_IN1, 0);
      ledcWrite(PINO_IN2, pwm);
      ledcWrite(PINO_IN3, pwm);
      ledcWrite(PINO_IN4, 0);
      break;

    case 'R':
      ledcWrite(PINO_IN1, pwm);
      ledcWrite(PINO_IN2, 0);
      ledcWrite(PINO_IN3, 0);
      ledcWrite(PINO_IN4, pwm);
      break;

    case 'D': // Curva aberta para flanquear (motor esquerdo 100%, direito 45%)
      ledcWrite(PINO_IN1, pwm);
      ledcWrite(PINO_IN2, 0);
      ledcWrite(PINO_IN3, pwm / 2);
      ledcWrite(PINO_IN4, 0);
      break;

    case 'C': // Círculo fechado (motor esquerdo forte, direito fraco)
      ledcWrite(PINO_IN1, pwm);
      ledcWrite(PINO_IN2, 0);
      ledcWrite(PINO_IN3, pwm / 3);
      ledcWrite(PINO_IN4, 0);
      break;
  }
}

void pararMotores() {
  ledcWrite(PINO_IN1, 0);
  ledcWrite(PINO_IN2, 0);
  ledcWrite(PINO_IN3, 0);
  ledcWrite(PINO_IN4, 0);
}