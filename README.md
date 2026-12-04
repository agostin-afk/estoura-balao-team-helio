# estoura-balao-team-helio
**Instituição:** Grupo de Robótica Competitiva (GRC)  
**Equipe:** Equipe Hélio. 

# 1. Introdução
Este documento tem como finalidade apresentar a documentação técnica do projeto de desenvolvimento de um robô móvel para a modalidade Estoura-Balão, realizado no âmbito do Grupo de Robótica Competitiva (GRC).

O projeto envolve o planejamento, a modelagem, o desenvolvimento dos sistemas de controle e elétrico, a integração dos componentes e a montagem de um robô capaz de participar de uma competição cujo objetivo consiste em estourar o balão do adversário enquanto preserva o nosso.

# 3. Objetivos
### 3.1. mecânica
- Desenvolver uma estrutura mecânica que comporte os componentes necessários ao funcionamento do robô.
- Implementar um sistema de acionamento dos motores responsável pela movimentação do robô.
### 3.2. controle
-  Desenvolver um sistema de controle capaz de receber e interpretar comandos remotos.
### 3.3. elétrico
- Projetar e implementar o sistema elétrico responsável pela alimentação e pelo acionamento dos componentes.
### 3.4. por fim
- Por fim desejamos integrar tudo isso em algo funcional (escopo).
# 4. escopo
- implementação da modelagem tridimensional.
- implementação do sistema elétrico e dos circuitos de acionamento.
- Implementação do sistema de controle e comunicação remota.
- Integração dos diferentes subsistemas do robô.
- montagem física do protótipo.
- realização de diversos testes e verificações de desempenho
# 4.5. nao escopo
- navegação autônoma.
- reconhecimento automático de adversários.
- sistemas de visão computacional.
# 5. requisitos funcionais
- O robô deve receber comandos de um operador por meio de um sistema de controle remoto.
- O robô deve ser capaz de se movimentar a partir dos comandos recebidos.
- O robô deve permitir a execução de movimentos de avanço e recuo.
- O robô deve permitir a realização de curvas para ambos os lados.
- O robô deve possuir um sistema de fixação para transportar um balão.
- o robô deve possuir uma clava espinhosa para estourar o balão adversário
# 5.5. requisitos não funcionais
-	O robô deve apresentar estabilidade durante a movimentação.
-	O sistema de controle deve responder adequadamente aos comandos.
-	O circuito deve possuir proteções elétricas mínimas.
-	A estrutura deve apresentar resistência mecânica suficiente para a competição.
-	O sistema deve apresentar alimentação elétrica estável.
-	O robô deve ser compacto e apresentar boa distribuição de massa.
# 6. restrições
| Componente | Quantidade |
|---|---:|
| Placa de desenvolvimento ESP-WROOM32 | 1 |
| Motor escovado DC de 6 V | 2 |
| Regulador de tensão L7805CV | 2 |
| Driver de motor DRV8833 | 1 |
| Placa perfurada | 1 |
| Capacitores e resistores | Disponível |
| Conectores, fios e protoboards | Disponível |
| Filamento para impressão 3D | Disponível |

IMPORTANTE: a utilização desses recursos deverá orientar as decisões relacionadas à modelagem.
# 7. Metodologia de Desenvolvimento

O desenvolvimento do robô foi estruturado de forma modular e iterativa, dividindo o projeto em subsistemas independentes (Mecânico, Elétrico/Eletrônico e Controle/Software) antes da integração final. Essa abordagem permitiu validar cada componente isoladamente e mitigar falhas de compatibilidade durante a montagem.

### 7.1. Arquitetura de Hardware e Sistema Elétrico

Para atender aos requisitos de estabilidade e proteção elétrica dentro das restrições de componentes, o circuito foi projetado separando as linhas de potência e de lógica:

* **Distribuição de Energia e Regulação:** A alimentação principal (7,5 V a 8,0 V) alimenta diretamente a etapa de potência da ponte H (**DRV8833**) e a entrada de um regulador linear **L7805CV**, responsável por fornecer 5,0 V estáveis exclusivamente para a placa **ESP-WROOM32**.
* **Estabilização e Filtragem:** Foi adicionado um capacitor eletrolítico de **100 µF** na saída de 5 V do regulador (próximo ao pino `VIN` do ESP32) para absorver quedas bruscas de tensão causadas pela corrente de partida (*inrush current*) dos motores DC de 6 V, evitando reinicializações por *brownout*.
* **Topologia de Aterramento:** Adotou-se uma malha de terra comum (*Star Ground*), concentrando as referências negativas da fonte, regulador, capacitor, driver e microcontrolador em um único nó para minimizar ruídos eletromagnéticos.
* **Acionamento dos Motores:** O pino de habilitação (`EEP`) do DRV8833 foi conectado diretamente à saída regulada de `3V3` do ESP32 para manter o estágio de saída ativo, enquanto os quatro canais de controle (`IN1` a `IN4`) foram mapeados nos pinos `GPIO 25, 26, 27 e 33`.

### 7.2. Desenvolvimento do Firmware (ESP32) e Controle Remoto

O sistema de controle foi desenvolvido em duas frentes integradas via comunicação sem fio **Bluetooth Clássico (SPP)**:

* **Firmware Embarcado (C++ / Arduino Core 3.x):** O código foi estruturado com travamento lógico dos pinos na inicialização (`LOW`) para evitar acionamentos involuntários no *boot*. Para o controle de velocidade e direção, utilizou-se a API `ledcAttach` com uma rampa de aceleração não-bloqueante baseada em `millis()`, suavizando o torque inicial e protegendo a ponte H contra inversões bruscas de sentido.
* **Aplicativo Mobile (Android / Kotlin + Jetpack Compose):** Desenvolveu-se uma interface dedicada em modo paisagem (*gamepad* tático) que envia caracteres de comando via socket RFCOMM (`F`, `B`, `L`, `R`, `T`, `S` e manobras pré-programadas `D`, `C`, `G`, `U`) em uma thread assíncrona dedicada, garantindo baixa latência e resposta imediata aos comandos do operador.

### 7.3. Modelagem Mecânica e Prototipagem

* **Design 3D e Manufatura Aditiva:** Com base nas dimensões físicas dos componentes eletrônicos, motores DC, suporte para o balão e geometria da clava espinhosa, a estrutura do chassi foi projetada em software CAD e fabricada via impressão 3D, priorizando baixo centro de gravidade e proteção interna da eletrônica.
* **Validação em Bancada e Migração:** Antes da fixação definitiva no chassi, o circuito foi validado em simulador (Wokwi) e prototipado em protoboard para testes de continuidade e carga, preparando o layout final para soldagem definitiva em placa perfurada a fim de eliminar falhas por mau contato mecânico.
# 8. testes e resultados
- motores testados individualmente (x)
- drive testado individualmente (x)
- esp32 testado individualmente (x)
- comunicação esps32 e drive testados (x)
- continuidade fios do drive testados (x)
- continuidade fios da esp32 testados (x)
- montagem do circuito completo nao funcionou por causa de mal contato do drive

