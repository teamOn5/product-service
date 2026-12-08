# 에러 응답 예시

아래 값은 응답 구조를 보여주는 예시다. 구현에는 해당 예외의 HTTP 상태와 서비스에서 정의한 에러 코드를 사용한다. 필드 검증 오류는 `errors`에 필드명, 거부된 값, 사유를 담는다.

```json
{
  "status": 400,
  "code": "PRODUCT4000",
  "message": "상품 정보가 올바르지 않습니다.",
  "data": null,
  "errors": [
    {
      "field": "productName",
      "value": "",
      "reason": "상품명은 필수입니다."
    }
  ],
  "timestamp": "2026-11-24T10:00:00Z"
}
```
