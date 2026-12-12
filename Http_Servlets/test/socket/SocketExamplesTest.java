package socket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/* Описание (2026): тесты четырёх сокет-примеров 2021 года: SocketRunner и SocketServerRunner (TCP),
 * DatagramRunner и DatagramServerRunner (UDP). Порт у примеров зашит в код - 7777, поэтому каждая сторона
 * запускается отдельным процессом java, как на двух терминалах: ввод подаётся в stdin процесса, вывод читается
 * целиком. Тесты проверяют ровно то, что исправлено в 2026 (fix 2026 в этих классах): клиент и сервер завершаются
 * без исключений при "stop", при закрытом соединении и при кончившемся вводе, а UDP-сервер печатает только
 * принятый текст, без нулевых символов буфера. Если порт 7777 занят, тесты пропускаются. */
@Timeout(value = 90, threadMode = Timeout.ThreadMode.SEPARATE_THREAD) // a hanging process must fail the test, not stop the build
public class SocketExamplesTest {

	private static final int PORT = 7777;
	private static final int PROCESS_TIMEOUT_SECONDS = 30;

	/** What a finished process printed (stdout and stderr together, line ends normalised) and its exit code. */
	private static final class Result {
		final int exitCode;
		final String output;

		Result(int exitCode, String output) {
			this.exitCode = exitCode;
			this.output = output;
		}
	}

	@BeforeAll
	static void portIsFree() {
		boolean free;
		try (ServerSocket tcp = new ServerSocket(PORT); DatagramSocket udp = new DatagramSocket(PORT)) {
			free = true;
		} catch (IOException busy) {
			free = false;
		}
		assumeTrue(free, "the port " + PORT + " is hard-coded in the examples and is busy on this machine");
	}

	private static Process start(String mainClass, String stdin) throws IOException {
		String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
		String classes = Path.of("target", "classes").toAbsolutePath().toString();
		ProcessBuilder builder = new ProcessBuilder(java, "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp",
				classes, mainClass);
		builder.redirectErrorStream(true);
		Process process = builder.start();
		// the examples read the keyboard (System.in): the whole "typed" text is written at once, then stdin is closed
		process.getOutputStream().write(stdin.getBytes(StandardCharsets.UTF_8));
		process.getOutputStream().close();
		return process;
	}

	private static Result finish(Process process) throws Exception {
		if (!process.waitFor(PROCESS_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
			process.destroyForcibly();
			throw new AssertionError("the process did not finish in " + PROCESS_TIMEOUT_SECONDS + " seconds");
		}
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		return new Result(process.exitValue(), output.replace("\r\n", "\n"));
	}

	/** Runs the TCP client until it connects: while the server is still starting, the client fails with ConnectException. */
	private static Result runClientWhenServerIsUp(String typed) throws Exception {
		Result result = null;
		for (int attempt = 0; attempt < 100; attempt++) {
			result = finish(start("socket.SocketRunner", typed));
			if (!result.output.contains("ConnectException")) {
				return result;
			}
			Thread.sleep(100);
		}
		return result;
	}

	/** One TCP session: returns {client result, server result}. */
	private static Result[] tcpSession(String serverInput, String clientInput) throws Exception {
		Process server = start("socket.SocketServerRunner", serverInput);
		Result client = runClientWhenServerIsUp(clientInput);
		return new Result[] { client, finish(server) };
	}

	@Test
	void stopEndsBothSidesAndTheAnswersComeBack() throws Exception {
		Result[] r = tcpSession("pong1\npong2\n", "ping1\nping2\nstop\n");
		// fix 2026: the client used to fail with EOFException after "stop"; "Responce from Serverpong1" had no separator
		assertEquals("Response from server: pong1\nResponse from server: pong2\n", r[0].output);
		assertEquals(0, r[0].exitCode);
		assertEquals("Client request ping1\nClient request ping2\n", r[1].output);
		assertEquals(0, r[1].exitCode);
	}

	@Test
	void clientEndingWithoutStopEndsTheServerToo() throws Exception {
		Result[] r = tcpSession("pong1\n", "ping1\n");
		assertEquals("Response from server: pong1\n", r[0].output);
		assertEquals(0, r[0].exitCode);
		// fix 2026: the server used to fail with EOFException when the client just closed the connection
		assertEquals("Client request ping1\n", r[1].output);
		assertEquals(0, r[1].exitCode);
	}

	@Test
	void serverWithNothingLeftToAnswerClosesTheConnection() throws Exception {
		Result[] r = tcpSession("pong1\n", "ping1\nping2\nstop\n");
		// fix 2026: the server used to fail with NoSuchElementException, and the client with EOFException
		assertEquals("Response from server: pong1\nThe server closed the connection\n", r[0].output);
		assertEquals(0, r[0].exitCode);
		assertEquals("Client request ping1\nClient request ping2\n", r[1].output);
		assertEquals(0, r[1].exitCode);
	}

	@Test
	void udpServerPrintsOnlyTheReceivedText() throws Exception {
		Process server = start("socket.DatagramServerRunner", "");
		// UDP has no connection: a datagram sent before the server is listening is lost, so the client sends again
		// until the server has received one packet and ended
		for (int attempt = 0; attempt < 100 && server.isAlive(); attempt++) {
			Result client = finish(start("socket.DatagramRunner", ""));
			assertEquals(0, client.exitCode, client.output);
			server.waitFor(200, TimeUnit.MILLISECONDS);
		}
		assertFalse(server.isAlive(), "the UDP server did not receive the datagram");
		Result r = finish(server);
		assertEquals(0, r.exitCode);
		// fix 2026: new String(buffer) printed the whole 512-byte buffer, hundreds of NUL characters after the text
		assertEquals("Hello from UDP client!", r.output.strip());
		assertTrue(r.output.indexOf('\0') < 0, "NUL characters in the output");
	}
}
