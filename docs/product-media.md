# 상품 이미지 업로드

판매자 Bearer 토큰으로 Gateway를 통해 호출한다. 상품 서비스는 활성 쇼핑몰의 소유자와 업로드 요청자의 계정 UUID를 확인한다.

1. `POST /api/v1/seller/shops/{shopUuid}/products/media/upload-url`에 파일 정보를 보낸다. JPEG, PNG, WebP와 1바이트부터 10 MiB까지 허용한다.

   ```json
   {
     "originalFileName": "autumn.png",
     "contentType": "image/png",
     "fileSize": 316481,
     "purpose": "PRODUCT_IMAGE"
   }
   ```

2. 발급은 `201 Created`를 반환한다. 응답의 `data.uploadUrl`로 브라우저가 파일을 직접 PUT한다. 기본 유효 시간은 300초다. `data.requiredHeaders`의 `Content-Type`을 그대로 사용한다. 서비스의 Bearer 토큰은 URL 발급과 완료 API 요청에 사용한다.
3. `POST /api/v1/seller/shops/{shopUuid}/products/media/{uploadId}/complete`를 `data.uploadId`로 본문 없이 호출한다. 서버가 S3의 객체 존재, 실제 크기와 Content-Type 메타데이터를 확인한다. 성공하면 `200 OK`와 `data.mediaId`, `data.fileUrl`을 반환한다. 같은 완료 요청을 반복하면 기존 미디어가 반환된다.
4. 상품 등록·수정에 완료 응답의 `mediaId`를 전달한다. 대표, 일반, 상세 이미지에서 같은 형식을 사용한다.

   ```json
   {
     "representativeImage": {
       "mediaId": "ca0bcaf9-c946-4394-880a-f8faf98f94be"
     }
   }
   ```

프론트엔드는 업로드와 완료 API가 모두 성공한 뒤 상품 등록을 호출한다. S3 PUT에 실패하면 같은 파일의 임시 URL을 다시 발급받아 업로드한다. 상품 등록만 실패한 경우에는 완료된 `mediaId`를 사용해 상품 등록을 다시 시도할 수 있다.

## 이미지 조회

- 업로드 완료 응답의 `fileUrl`과 상품 이미지 URL은 `/api/v1/products/media/{fileId}` 를 가리킨다. 프론트엔드와 API 호스트가 다르면 `MEDIA_API_ORIGIN`에 게이트웨이의 전체 origin을 설정한다.
- 상품 목록·상세의 `imageUrl`도 같은 경로로만 내린다. 라이브 `/api/v1/media/**` 는 쓰지 않는다. `fileId`는 `product_image.media_id` 또는 `image_path`(예: `product/{fileId}.jpg`)·`image_url`에서 추출한다.
- `GET /api/v1/products/media/{fileId}`는 먼저 완료된 `product_media`를 찾고, 없으면 `product_image`의 `image_path`/`image_url`에서 `{fileId}`를 찾아 `image_path`를 S3 키로 Presigned GET `302`한다. 라이브 미디어로 넘기지 않는다.
- 게이트웨이 `/api/v1/products/**` 라우트에 포함되며, 해당 GET만 공개 허용해야 한다.

배포 후에는 로그아웃 상태에서 게이트웨이의 `GET /api/v1/products/media/{fileId}`를 확인한다. `302`이면 브라우저가 임시 주소로 이동한다. `401`이면 게이트웨이 공개 GET 설정을, `302` 이후 이동한 주소에서 `403`이면 S3 읽기 권한과 URL 만료 여부를 확인한다.

## 프론트엔드 연결 현황

`front-end`의 `uploadMedia.ts`는 파일을 브라우저에서 직접 PUT하고, 판매자 상품 서버 액션은 로그인 세션의 토큰을 사용한다. 확인한 `front-end` 기본 브랜치에서는 `API_MODE=api`일 때 상품 미디어 포트와 상품 등록이 미지원으로 반환된다. 미디어 어댑터에 있는 `/api/v1/seller/products/media`는 임시 경로다. 실제 발급·완료 호출에는 상품 화면이 이미 보유한 `shopUuid`를 사용한다.

상품 화면에서 쓰는 `PRODUCT_THUMBNAIL`, `PRODUCT_DETAIL`, `PRODUCT_CONTENT`는 화면 분류다. 현재 상품 미디어 API는 `PRODUCT_IMAGE`를 받는다. 대표·상세 구분은 상품 등록 요청의 `representativeImage`, `detailImages`에서 표현한다. 파일 크기 제한은 API 기준 10 MiB다.

게이트웨이 `isPublicCatalogGet`에 `/api/v1/products/media/**` GET을 허용해야 로그아웃·`<img>` 접근이 `302`까지 도달한다.

## 로컬 설정

AWS CLI 또는 SDK에서 사용할 프로필 파일은 Windows 사용자 폴더 아래 `.aws`에 둔다. 파일 이름은 확장자 없이 `credentials`, `config`다. `credentials`에서 프로필 이름이 `[product-media]`이면 `config`에서는 `[profile product-media]`를 사용한다. 임시 키를 사용하는 `credentials`에는 세션 토큰도 필요하다.

```dotenv
AWS_S3_BUCKET=실제-버킷-이름
AWS_S3_REGION=ap-northeast-2
AWS_PROFILE=product-media
MEDIA_UPLOAD_TTL_SECONDS=300
MEDIA_DOWNLOAD_TTL_SECONDS=600
MEDIA_API_ORIGIN=
```

로컬에서 프로젝트 루트의 `.env`를 적용할 때는 PowerShell에서 아래 명령으로 실행한다.

```powershell
.\gradlew.bat bootRun --args="--spring.config.import=file:./.env[.properties]"
```

## 배포 설정

- 개발·운영 워크플로는 GitHub Secrets의 `AWS_S3_BUCKET`과 `AWS_S3_REGION`을 상품 컨테이너에 전달한다. `MEDIA_UPLOAD_TTL_SECONDS`, `MEDIA_DOWNLOAD_TTL_SECONDS`, `MEDIA_API_ORIGIN`은 GitHub Variables에서 선택적으로 설정한다.
- 개발에서는 self-hosted 러너 계정의 `.aws/config`와 `.aws/credentials`를 읽기 전용으로 마운트한다. 기본 프로필은 `livepick-dev`다. 운영은 EC2 IAM 역할을 사용한다.
- 판매자 업로드가 쇼핑몰 소유권을 확인할 수 있도록 `PRODUCT_SHOP_BASE_URL`을 설정한다. 업로드한 미디어로 상품을 등록하려면 `PRODUCT_CATEGORY_BASE_URL`도 설정한다.
- 서버 역할을 사용하는 환경에서는 AWS 프로필을 비워 SDK의 기본 자격 증명 체인을 사용한다. 버킷의 상품 키 범위에 `s3:PutObject`와 `s3:GetObject`가 필요하다. 누락된 객체를 404로 분류하려면 해당 범위의 `s3:ListBucket` 권한도 필요하다. 서명한 AWS 자격 증명이 먼저 만료되면 URL도 함께 만료된다.
- S3 CORS에서 프론트엔드 origin, PUT, 업로드 헤더 `Content-Type`을 허용하는지 확인한다. DB 스키마를 직접 관리하는 환경에는 [상품 미디어 DDL](product-media.sql)을 적용한다.
- 완료 API의 409는 미업로드·만료·메타데이터 불일치 상태다. 404는 현재 판매자와 쇼핑몰에 속하는 업로드가 없을 때 반환한다. 스토리지 설정·권한·연결에 문제가 있으면 503을 반환한다.
