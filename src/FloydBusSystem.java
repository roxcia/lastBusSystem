import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Random;

public class FloydBusSystem {
    // 定义常量：最大站点数、无穷大、站间耗时
    private static final int MAX_STATIONS = 100;
    private static final int INF = 999999;
    private static final int TRAVEL_TIME = 5;

    // --- 核心数据结构：完全使用原生数组 ---
    private String[] stationNames = new String[MAX_STATIONS]; // 索引 -> 站名
    private int[][] dist = new int[MAX_STATIONS][MAX_STATIONS]; // 邻接矩阵（耗时）
    private int[][] nextStation = new int[MAX_STATIONS][MAX_STATIONS]; // 路径恢复矩阵
    private String[][] lineNames = new String[MAX_STATIONS][MAX_STATIONS]; // 记录路段所属线路
    private int stationCount = 0;

    public FloydBusSystem() {
        resetMatrices();
    }

    // 初始化矩阵
    private void resetMatrices() {
        for (int i = 0; i < MAX_STATIONS; i++) {
            for (int j = 0; j < MAX_STATIONS; j++) {
                dist[i][j] = (i == j) ? 0 : INF;
                nextStation[i][j] = -1;
                lineNames[i][j] = null;
            }
        }
    }

    // 手动实现站名到索引的映射（替代 HashMap）
    private int getStationId(String name) {
        for (int i = 0; i < stationCount; i++) {
            if (stationNames[i].equals(name)) return i;
        }
        if (stationCount >= MAX_STATIONS) return -1;
        stationNames[stationCount] = name;
        return stationCount++;
    }

    // 添加单条路段
    private void addEdge(String line, String s1, String s2) {
        int u = getStationId(s1);
        int v = getStationId(s2);
        if (u != -1 && v != -1) {
            dist[u][v] = dist[v][u] = TRAVEL_TIME;
            nextStation[u][v] = v;
            nextStation[v][u] = u;
            lineNames[u][v] = lineNames[v][u] = line;
        }
    }

    // --- 核心算法：Floyd-Warshall (动态规划) ---
    public void runFloyd() {
        for (int k = 0; k < stationCount; k++) {
            for (int i = 0; i < stationCount; i++) {
                for (int j = 0; j < stationCount; j++) {
                    if (dist[i][k] + dist[k][j] < dist[i][j]) {
                        dist[i][j] = dist[i][k] + dist[k][j];
                        nextStation[i][j] = nextStation[i][k];
                    }
                }
            }
        }
    }

    // --- 提高要求 (3): 文件读取 ---
    public void loadFromFile(String path) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] p = line.split(" ");
                if (p.length < 3) continue;
                for (int i = 1; i < p.length - 1; i++) {
                    addEdge(p[0], p[i], p[i+1]);
                }
            }
            runFloyd();
            System.out.println("成功加载数据文件，站点总数: " + stationCount);
        } catch (Exception e) {
            System.out.println("读取文件出错: " + e.getMessage());
        }
    }

    // --- 提高要求 (4): 随机生成并存入文件 ---
    public void generateAndSaveRandom(String path) {
        resetMatrices();
        stationCount = 0;
        Random r = new Random();
        int numLines = 6;
        String[][] tempStorage = new String[numLines][15];

        for (int i = 0; i < numLines; i++) {
            String lineName = (i + 1) + "路";
            tempStorage[i][0] = lineName;
            int stops = 4 + r.nextInt(4);
            String last = "S" + r.nextInt(20);
            tempStorage[i][1] = last;
            for (int j = 0; j < stops; j++) {
                String curr = "S" + r.nextInt(20);
                if (!curr.equals(last)) {
                    addEdge(lineName, last, curr);
                    tempStorage[i][j + 2] = curr;
                    last = curr;
                }
            }
        }
        runFloyd();

        // 写入文件
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(path), "UTF-8"))) {
            for (int i = 0; i < numLines; i++) {
                StringBuilder sb = new StringBuilder();
                for (int j = 0; j < tempStorage[i].length; j++) {
                    if (tempStorage[i][j] == null) break;
                    sb.append(tempStorage[i][j]).append(" ");
                }
                bw.write(sb.toString().trim());
                bw.newLine();
            }
            System.out.println("随机数据已生成并保存至: " + path);
        } catch (IOException e) {
            System.out.println("保存随机文件失败。");
        }
    }

    // --- 路径检索与换乘识别 ---
    public String query(String start, String end) {
        int u = -1, v = -1;
        for (int i = 0; i < stationCount; i++) {
            if (stationNames[i].equals(start)) u = i;
            if (stationNames[i].equals(end)) v = i;
        }
        if (u == -1 || v == -1 || dist[u][v] >= INF) return "无法找到路径。";

        StringBuilder sb = new StringBuilder("最短耗时: " + dist[u][v] + " 分钟\n路径: [" + start + "]");
        int curr = u;
        String lastLine = null;
        while (curr != v) {
            int next = nextStation[curr][v];
            String currentLine = lineNames[curr][next];
            // 换乘逻辑：如果当前段线路名与上一段不同，且不是第一段，则提示换乘
            if (lastLine != null && !currentLine.equals(lastLine)) {
                sb.append("\n  [在 ").append(stationNames[curr]).append(" 换乘 ").append(currentLine).append("]");
            } else if (lastLine == null) {
                sb.append(" 乘坐 <").append(currentLine).append(">");
            }
            sb.append(" -> [").append(stationNames[next]).append("]");
            lastLine = currentLine;
            curr = next;
        }
        return sb.toString();
    }

    // 启动接口
    public void startServer(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/search", exchange -> {
            exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
            String queryStr = exchange.getRequestURI().getQuery();
            String res = "Query Error";
            if (queryStr != null) {
                String f = "", t = "";
                for (String param : queryStr.split("&")) {
                    String[] pair = param.split("=");
                    if (pair[0].equals("from")) f = java.net.URLDecoder.decode(pair[1], "UTF-8");
                    if (pair[0].equals("to")) t = java.net.URLDecoder.decode(pair[1], "UTF-8");
                }
                res = query(f, t);
            }
            byte[] bytes = res.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.getResponseBody().close();
        });
        server.start();
        System.out.println("后端服务已启动。");
    }
}