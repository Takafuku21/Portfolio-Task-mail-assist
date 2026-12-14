package com.taskmailassist.service;

import java.util.Base64;
import org.apache.poi.common.usermodel.PictureType;
import static com.taskmailassist.service.DocumentFiles.invalid;

/** Logos are the bounded, locally validated data URLs from the Phase 5 address book. */
record DocumentLogo(PictureType type,byte[] bytes) {
    static DocumentLogo read(String url){
        int comma=url.indexOf(',');
        if(comma<0||url.length()>2_800_000)throw invalid("Invalid contact logo");
        var type=switch(url.substring(0,comma)){
            case "data:image/png;base64" -> PictureType.PNG;
            case "data:image/jpeg;base64" -> PictureType.JPEG;
            case "data:image/gif;base64" -> PictureType.GIF;
            default -> throw invalid("Unsupported contact logo");
        };
        return new DocumentLogo(type,Base64.getDecoder().decode(url.substring(comma+1)));
    }
}
