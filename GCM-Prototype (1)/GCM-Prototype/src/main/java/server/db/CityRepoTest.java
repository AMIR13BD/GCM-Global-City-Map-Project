package server.db;

import common.dto.CityDTO;

import java.util.List;

public class CityRepoTest {

    public static void main(String[] args) {
        try {
            CityRepository repo = new CityRepository();
            List<CityDTO> cities = repo.getCities();
            System.out.println("Cities returned: " + cities.size());
            for (CityDTO c : cities) {
                System.out.println(c);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
