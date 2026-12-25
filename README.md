# 카 라디오 (com.carradio) 2.0

차량용 AI박스와 폰에서 쓰는 개인용 인터넷 라디오 앱. 자세한 내용은 「카 라디오 앱 인수인계서」 참고.

## 빌드 (Ubuntu 24.04에서 확인)
    sudo apt install aapt apksigner zipalign dalvik-exchange libandroid-23-java default-jdk
    bash build.sh            # 결과: out/CarRadio.apk

새로 배포할 때는 AndroidManifest.xml의 versionCode를 1 올린다.

## 서명 키
release.jks가 바뀌면 기존 앱 위에 덮어 설치할 수 없다. 잃어버리지 말고, 공개하지 않는다.

## 채널 수정
stations_seoul.txt(수도권)와 gen_stations.py(지방·영상·유튜브·편성)를 고친 뒤
    python3 gen_stations.py  # assets/stations.json을 다시 만든다

## 화면 시험 (playwright와 구글 크롬 필요, 이 폴더에서 실행)
    python3 test/ui.py       # order, scroll, video, guide, shape, sleep, fold도 같은 방식

## 참고한 공개 자료
방송·편성 주소 형식: BSofDeath/radio.bsod.kr, shaterguy/OnRadio, blomdhal22/k-iradio(MIT), Kang-Jacob-GitLB/episodive (모두 GitHub)
