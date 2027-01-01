package com.piyo.server.concert.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 공연을 진행하는 아티스트의 활동명과 프로필 이미지 키를 보관한다. */
@Entity
@Table(name = "artist")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Artist {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(name = "image_key", length = 512)
    private String imageKey;

    /** 프로필 이미지가 없는 아티스트도 등록할 수 있다. */
    public Artist(String name, String imageKey) {
        this.name = name;
        this.imageKey = imageKey;
    }
}
