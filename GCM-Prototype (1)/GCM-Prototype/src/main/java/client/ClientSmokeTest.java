package client;

import common.protocol.GetCityMapsPayload;
import common.protocol.Request;
import common.protocol.RequestType;
import common.protocol.Response;

public class ClientSmokeTest {

    public static void main(String[] args) {
        try {
            String host = (args != null && args.length >= 1) ? args[0] : System.getProperty("server.host", "localhost");


            int port = 55555;
            if (args != null && args.length >= 2) {
                try { port = Integer.parseInt(args[1]); } catch (NumberFormatException ignored) {}
            } else {
                try { port = Integer.parseInt(System.getProperty("server.port", "55555")); } catch (NumberFormatException ignored) {}
            }

            SimpleClient c = new SimpleClient(host, port);

            System.out.println("---- GET_CITIES ----");
            Response r1 = c.send(new Request(RequestType.GET_CITIES, null));
            System.out.println(r1);

            System.out.println("---- GET_CITY_MAPS(cityId=1) ----");
            Response r2 = c.send(new Request(RequestType.GET_CITY_MAPS, new GetCityMapsPayload(1)));
            System.out.println(r2);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
