public class Request {
    String request;
    boolean isProxy;
public Request(String request){
    this.request=request;
    isProxy=false;
}
    public Request(String request,boolean b) {
    this.request=request;
    isProxy=b;
    }
}
