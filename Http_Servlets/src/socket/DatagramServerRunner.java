package socket;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;

/* Описание (2026): UDP-сервер (курс dmdev, тема «сокеты»): слушает порт 7777, принимает одну датаграмму от
 * socket.DatagramRunner, печатает её текст и завершается. */
public class DatagramServerRunner {
	public static void main(String[] args) throws IOException {
		try(DatagramSocket datagramSocket = new DatagramSocket(7777)) {
			byte[] buffer = new byte[512];
			DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
			datagramSocket.receive(packet);
			// fix 2026: new String(buffer) печатал весь буфер из 512 байт - после текста шли сотни нулевых символов;
			// берём только принятые байты
			System.out.println(new String(packet.getData(), 0, packet.getLength()));
		}
	}
}
