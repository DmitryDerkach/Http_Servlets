package socket;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;

public class DatagramRunner {
	public static void main(String[] args) throws IOException {
		InetAddress inetAddress = InetAddress.getByName("localhost");
		try(DatagramSocket datagramSocket = new DatagramSocket()) {
			byte[] bytes = "Hello from UDP client!".getBytes();
			DatagramPacket paket = new DatagramPacket(bytes, bytes.length, inetAddress, 7777);
			datagramSocket.send(paket);
		}
	}
}
