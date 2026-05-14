package server.db;

import common.dto.MapDTO;

import java.util.List;

public class MapRepoTest {

    public static void main(String[] args) {
        try {
            int cityIdToTest = 1; // change if you want
            MapRepository repo = new MapRepository();
            List<MapDTO> maps = repo.getMapsByCity(cityIdToTest);

            System.out.println("Maps returned for cityId=" + cityIdToTest + ": " + maps.size());
            for (MapDTO m : maps) {
                System.out.println(m);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
