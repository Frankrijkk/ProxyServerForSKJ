import java.util.Objects;

public class ServerInfo {
    private String ip;
    private int port;
    private String language;

    ServerInfo(String ip, int port,String language) {
        this.ip = ip;
        this.port = port;
        this.language = language;
    }

    public String getIp() {
        return ip;
    }

    public int getPort() {
        return port;
    }

    public String getLanguage() {
        return language;
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        ServerInfo that = (ServerInfo) o;
        return port == that.port && Objects.equals(ip, that.ip) ;
    }

    @Override
    public int hashCode() {
        return Objects.hash(ip, port,language);
    }

    @Override
    public String toString() {
        return language+";"+ip+":"+port;
    }
}
