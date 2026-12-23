package com.example.data

object SetupSnippets {

    val ARDUINO_UNO_SKETCH = """
// Arduino Uno + HC-05 Bluetooth Telemetry Sender
// Pins: HC-05 TX->10, RX->11 (via voltage divider)
#include <SoftwareSerial.h>
SoftwareSerial btSerial(10, 11);

unsigned long pulseCount = 0;
float piezoWh = 0.0, solarWh = 0.0;

void setup() {
  Serial.begin(9600);
  btSerial.begin(9600);
}

void loop() {
  float piezoV = analogRead(A0) * (12.0 / 1023.0);
  float solarV = analogRead(A1) * (25.0 / 1023.0);
  float battV  = analogRead(A2) * (16.5 / 1023.0);
  int passengers = 28; // Replace with IR/load sensor count

  float piezoMa = piezoV * 24.0;
  float piezoW  = (piezoV * piezoMa) / 1000.0;
  float solarA  = solarV * 0.073;
  float solarW  = solarV * solarA;
  if (piezoV > 2.5) pulseCount++;
  piezoWh += piezoW * (0.5 / 3600.0);
  solarWh += solarW * (0.5 / 3600.0);

  String json = "{\"timestamp\":\"2026-12-23T16:00:00Z\","
    "\"source\":\"bluetooth\","
    "\"piezo\":{\"voltageV\":" + String(piezoV, 2) +
      ",\"currentMa\":" + String(piezoMa, 1) +
      ",\"powerW\":" + String(piezoW, 2) +
      ",\"energyWh\":" + String(piezoWh, 2) +
      ",\"pulseCount\":" + String(pulseCount) + "},"
    "\"solar\":{\"voltageV\":" + String(solarV, 2) +
      ",\"currentA\":" + String(solarA, 2) +
      ",\"powerW\":" + String(solarW, 2) +
      ",\"energyWh\":" + String(solarWh, 2) +
      ",\"efficiencyPct\":82},"
    "\"battery\":{\"socPct\":78,\"voltageV\":" + String(battV, 2) +
      ",\"netPowerW\":" + String(solarW + piezoW - 7.2, 2) +
      ",\"tempC\":31.4,\"status\":\"charging\"},"
    "\"gps\":{\"lat\":13.0827,\"lng\":80.2707,\"speedKmh\":32.5,"
      "\"headingDeg\":145,\"routeProgressPct\":62},"
    "\"load\":{\"passengers\":" + String(passengers) +
      ",\"maxCapacity\":40,\"weightKg\":" + String(passengers * 70) +
      ",\"maxWeightKg\":2800,\"status\":\"normal\"},"
    "\"alerts\":[]}";

  btSerial.println(json);
  Serial.println(json);
  delay(500);
}
""".trimIndent()

    val NODE_LOCAL_SERVER = """
// Local Serial-to-WebSocket Bridge (server.js)
// npm install ws serialport @serialport/parser-readline
const WebSocket = require('ws');
const { SerialPort } = require('serialport');
const { ReadlineParser } = require('@serialport/parser-readline');

const wss = new WebSocket.Server({ port: 8080, path: '/telemetry' });
const port = new SerialPort({ path: 'COM5', baudRate: 9600 }); // or /dev/rfcomm0
const parser = port.pipe(new ReadlineParser({ delimiter: '\n' }));

parser.on('data', (line) => {
  const payload = line.trim();
  if (!payload.startsWith('{')) return;
  wss.clients.forEach((client) => {
    if (client.readyState === WebSocket.OPEN) {
      client.send(payload);
    }
  });
});

console.log('Telemetry WS live at ws://0.0.0.0:8080/telemetry');
""".trimIndent()

    val QUICK_START_STEPS = """
1. Pair your HC-05/HC-06 module (PIN usually 1234 or 0000) in Android Bluetooth Settings.
2. For direct Bluetooth: switch Mode to Bluetooth above, grant permission, and select HC-05.
3. For Local Server Wi-Fi/Hotspot: connect phone & laptop to the same hotspot, run `node server.js`, and point Local WS URL to `ws://<LAPTOP_IP>:8080/telemetry`.
4. If hardware is disconnected, stay in Simulation mode to preview all charts, alerts, and the 3D Digital Twin.
""".trimIndent()
}
