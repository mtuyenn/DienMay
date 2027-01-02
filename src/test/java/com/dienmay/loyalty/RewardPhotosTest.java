package com.dienmay.loyalty;

import org.junit.jupiter.api.Test;
import javax.imageio.ImageIO;
import java.nio.file.*;
import static org.assertj.core.api.Assertions.*;

class RewardPhotosTest {
    @Test void allThirteenProductPhotosAreLocalDecodableImages()throws Exception{
        Path directory=Path.of("src/main/resources/static/images/rewards");
        try(var paths=Files.list(directory)){
            var photos=paths.filter(p->p.toString().endsWith(".jpg")).toList();assertThat(photos).hasSize(13);
            for(var photo:photos){var image=ImageIO.read(photo.toFile());assertThat(image).as(photo.toString()).isNotNull();assertThat(image.getWidth()).isGreaterThanOrEqualTo(150);assertThat(image.getHeight()).isGreaterThanOrEqualTo(150);}
        }
    }
}
