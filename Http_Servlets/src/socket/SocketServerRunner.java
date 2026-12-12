package socket;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Scanner;

/* Описание (2026): TCP-сервер на сокетах (курс dmdev, тема «сокеты»). Ждёт одного клиента (socket.SocketRunner)
 * на порту 7777; ответ на каждую присланную строку вводится с КЛАВИАТУРЫ сервера (Scanner(System.in)) и
 * отправляется клиенту. Заканчивает, когда клиент прислал "stop" или закрыл соединение, либо когда у сервера
 * кончился ввод. Запускать нужно первым. */
public class SocketServerRunner {
public static void main(String[] args) throws IOException {
	try (ServerSocket serverSocket = new ServerSocket(7777);
		Socket socket = serverSocket.accept();
		DataOutputStream dataOutputStream = new DataOutputStream(socket.getOutputStream());
		DataInputStream dataInputStream = new DataInputStream(socket.getInputStream());
		Scanner scanner = new Scanner(System.in)) {
		String request = readRequest(dataInputStream);
			while (!"stop".equals(request)) {
				System.out.println("Client request " + request);
				// fix 2026: если у сервера кончился ввод, отвечать нечем - завершаемся (сокет закроется, клиент увидит
				// конец соединения); раньше здесь падал NoSuchElementException
				if (!scanner.hasNextLine()) {
					break;
				}
				String response = scanner.nextLine();
				dataOutputStream.writeUTF(response);
				request = readRequest(dataInputStream);
			}
		}
	}

	// fix 2026: клиент закрыл соединение без "stop" - раньше readUTF() падал с EOFException; теперь это то же,
	// что и "stop"
	private static String readRequest(DataInputStream dataInputStream) throws IOException {
		try {
			return dataInputStream.readUTF();
		} catch (EOFException e) {
			return "stop";
		}
	}
}

