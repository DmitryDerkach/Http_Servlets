package socket;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.Socket;
import java.util.Scanner;

/* Описание (2026): TCP-клиент на сокетах (курс dmdev, тема «сокеты»). Подключается к socket.SocketServerRunner
 * (localhost:7777), читает строки с КЛАВИАТУРЫ (Scanner(System.in)), отправляет каждую серверу (writeUTF)
 * и печатает ответ (readUTF). Строка "stop" завершает работу клиента и сервера. Сначала запускают сервер. */
public class SocketRunner {
	public static void main(String[] args) throws IOException {
		InetAddress inetAddress = Inet4Address.getByName("localhost");
		try(Socket socket = new Socket(inetAddress, 7777);
			DataOutputStream outputStream = new DataOutputStream(socket.getOutputStream()); 
			DataInputStream inputStream = new DataInputStream(socket.getInputStream());
			Scanner scanner = new Scanner(System.in)) {
			while (scanner.hasNextLine()) {
				String request = scanner.nextLine();
				outputStream.writeUTF(request);
				// fix 2026: после "stop" сервер закрывает соединение и ничего не отвечает - раньше клиент ждал ответ
				// и падал с EOFException
				if ("stop".equals(request)) {
					break;
				}
				try {
					// fix 2026: опечатка "Responce" и не было разделителя: печаталось "Responce from Serverpong1"
					System.out.println("Response from server: " + inputStream.readUTF());
				} catch (EOFException e) {
					// fix 2026: сервер закрыл соединение раньше (например, у него кончился ввод) - это конец, а не ошибка
					System.out.println("The server closed the connection");
					break;
				}
			}
			
		}
	}
}
