import java.io.File;
import java.io.IOException;

public class Main {
    public static void main(String[] args) throws IOException {
        FloydBusSystem sys = new FloydBusSystem();

        String officialFile = "bus_data.txt";
        String generatedFile = "bus_data_generated.txt";

        File f1 = new File(officialFile);

        if (f1.exists()) {
            System.out.println(">>> 发现正式数据文件，执行文件调入模式...");
            sys.loadFromFile(officialFile);
        } else {
            System.out.println(">>> 未发现正式文件，执行随机生成并固化模式...");
            // 如果没有正式文件，就生成随机数据并保存，下次运行就能直接用了
            sys.generateAndSaveRandom(generatedFile);
        }

        // 启动 Web 服务供前端连接
        sys.startServer(8080);
    }
}