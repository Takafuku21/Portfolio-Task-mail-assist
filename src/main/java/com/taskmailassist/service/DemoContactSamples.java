package com.taskmailassist.service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import com.taskmailassist.mapper.Phase5Mapper;
import tools.jackson.databind.json.JsonMapper;

/** Immutable, packaged originals copied into each new demo workspace's contact records. */
final class DemoContactSamples {
    private DemoContactSamples() {}
    static String contactId(String workspace, int number) {
        return UUID.nameUUIDFromBytes((workspace + ":demo-contact:" + number).getBytes(StandardCharsets.UTF_8)).toString();
    }
    static void seed(String ws, Phase5Mapper mapper, JsonMapper json) {
        try (var input = DemoContactSamples.class.getResourceAsStream("/demo/contacts.csv")) {
            if (input == null) throw new IOException("Missing demo contact manifest");
            try (var parser = CSVParser.parse(new InputStreamReader(input, StandardCharsets.UTF_8),
                    CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get())) {
                int number = 0;
                for (var row : parser) {
                    number++;
                    String categoryId = UUID.nameUUIDFromBytes((ws + ":demo-category:" + number).getBytes(StandardCharsets.UTF_8)).toString();
                    mapper.addCategory(Map.of("id",categoryId,"ws",ws,"name",row.get("category"),"nameEn",row.get("category"),"position",number));
                    String image;
                    try (var portrait = DemoContactSamples.class.getResourceAsStream("/demo/portraits/" + row.get("file"))) {
                        if (portrait == null) throw new IOException("Missing portrait: " + row.get("file"));
                        image = "data:image/png;base64," + Base64.getEncoder().encodeToString(portrait.readAllBytes());
                    }
                    var data = new LinkedHashMap<String,Object>();
                    data.put("companyName",row.get("company")); data.put("contactName",row.get("name"));
                    data.put("email",row.get("email")); data.put("companyCode",String.format(Locale.ROOT,"DEMO-%02d",number));
                    data.put("categoryId",categoryId); data.put("role",row.get("category"));
                    data.put("language",number>=4&&number<=6?"en":"ja");
                    data.put("country",number>=4&&number<=6?"海外（架空）":"日本");
                    data.put("note","架空のデモ担当者 · " + row.get("category"));
                    data.put("imageData",image);
                    var p = new HashMap<String,Object>(data);
                    p.put("id",contactId(ws,number)); p.put("ws",ws); p.put("favorite",false); p.put("position",number);
                    p.put("payload",json.writeValueAsString(data)); mapper.addContact(p);
                }
                if(number!=16) throw new IOException("Expected 16 demo contacts");
            }
            // Keep the sample product associations while also matching the seeded order products.
            for(var product : Map.of("SENSOR-A",4,"MOTOR-B",5,"Industrial valves",4,"Control modules",5,
                    "Steel fittings",3,"Valve seal kits",4,"Pressure gauges",3,"Transfer pumps",4,"Hydraulic hoses",3).entrySet())
                mapper.putMapping(Map.of("ws",ws,"contactId",contactId(ws,product.getValue()),"productKey",product.getKey(),"sourceColumnId","product"));
        } catch (IOException e) { throw new IllegalStateException("Cannot initialize demo contacts",e); }
    }
}
