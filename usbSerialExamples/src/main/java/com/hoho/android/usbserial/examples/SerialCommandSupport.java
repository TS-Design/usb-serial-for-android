package com.hoho.android.usbserial.examples;

import android.content.Context;
import android.widget.Toast;

import com.hoho.android.usbserial.driver.UsbSerialPort;

final class SerialCommandSupport {

    interface ErrorHandler {
        void onError(Exception e);
    }

    interface PayloadObserver {
        void onPayload(String payload);
    }

    private SerialCommandSupport() {
    }

    static boolean sendJson(String cmd, String value,
                            boolean connected,
                            Context context,
                            UsbSerialPort usbSerialPort,
                            int writeWaitMillis,
                            ErrorHandler errorHandler,
                            PayloadObserver payloadObserver) {
        StringBuilder json = new StringBuilder();
        json.append("{\"")
                .append(cmd)
                .append("\":")
                .append(value)
                .append("}");
        send(json.toString(), connected, context, usbSerialPort, writeWaitMillis, errorHandler, payloadObserver);
        return true;
    }

    static void send(String str,
                     boolean connected,
                     Context context,
                     UsbSerialPort usbSerialPort,
                     int writeWaitMillis,
                     ErrorHandler errorHandler,
                     PayloadObserver payloadObserver) {
        if (!connected || usbSerialPort == null) {
            if (context != null) {
                Toast.makeText(context, "not connected", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        try {
            if (payloadObserver != null) {
                payloadObserver.onPayload(str);
            }
            byte[] data = (str + '\n').getBytes();
            usbSerialPort.write(data, writeWaitMillis);
        } catch (Exception e) {
            if (errorHandler != null) {
                errorHandler.onError(e);
            }
        }
    }
}

