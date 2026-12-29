## Bản Tiếng Việt

### [Kết quả điều tra] Cơ chế hiển thị Kanji khi nhập ký tự nửa chiều rộng (`半角`) vào trường `PIC N` (Fujitsu Mainframe / WSMGR(64bit) V9.3.0)

**1. Tóm tắt luồng xử lý mức byte**  
Trên **WSMGR(64bit) V9.3.0**, khi chuyển chế độ nhập sang nửa chiều rộng (`半角`) trong trường `PIC N` và nhấn Enter, chuỗi byte **EBCDIC 1-byte** đi vào vùng `PIC N` và khi xuất lại màn hình được giải mã theo từng cặp **JEF 2-byte (`JIS X 0208 + X'8080'`)**:

```text
[WSMGR: nhập 半角]      [Host: lưu vào PIC N]         [Host → WSMGR: xuất JEF 2-byte]
  "AA" ──(EBCDIC)──▶  X'C1C1' (giữ nguyên byte)  ──(JEF = JIS+8080)──▶ JIS 4141 → "疏"
  "11" ──(EBCDIC)──▶  X'F1F1' (giữ nguyên byte)  ──(JEF = JIS+8080)──▶ JIS 7171 → "髑"
  "33" ──(EBCDIC)──▶  X'F3F3' (giữ nguyên byte)  ──(JEF = JIS+8080)──▶ JIS 7373 → "齠"
  "44" ──(EBCDIC)──▶  X'F4F4' (giữ nguyên byte)  ──(ngoài JIS X 0208)─▶ "■" / trắng
  "99" ──(EBCDIC)──▶  X'F9F9' (giữ nguyên byte)  ──(ngoài JEF chuẩn)──▶ "■" / trắng
  "A"  ──(EBCDIC)──▶  X'C140' (padding X'40')    ──(byte 2 ngoài A1-FE)▶ "■" / trắng
```

**2. Điểm mấu chốt về mã ký tự**
- **WSMGR(64bit) V9.3.0:** Trong `日本語フィールド`, người dùng có thể đổi trạng thái shift sang `半角`. Khi nhập `半角`, WSMGR gửi mã **EBCDIC 1-byte** (`A`=`C1`..`Z`=`E9`, `0`=`F0`..`9`=`F9`, khoảng trắng=`40`).
- **Host (`PIC N` / `K属性`):** Vùng dữ liệu lưu thuần mã **JEF 2-byte** (không chứa shift code `0x28`/`0x29`). Khi xuất ra màn hình, toàn bộ dải byte trong vùng `PIC N` được bọc shift code tiếng Nhật và đọc theo đơn vị 2 byte JEF.
- **Vùng trùng lặp mã (`EBCDIC` ↔ `JEF`):**
  - Vùng chữ Hán JIS trong JEF (`JIS X 0208 + X'8080'`) nằm trong dải `B0A1`–`F4A6` (JIS cấp 2 kết thúc tại `F4A6` = `熙`).
  - Các ký tự `A`–`Z` (`C1`–`E9`) và `0`–`3` (`F0`–`F3`) nằm trong vùng này nên khi ghép 2 byte liên tiếp sẽ khớp chữ Kanji tương ứng (`C1C1`=`疏`, `F1F1`=`髑`, `F3F3`=`齠`).
  - Các cặp `44`–`99` (`F4F4`–`F9F9`) và chuỗi lẻ ký tự (`C140`) rơi ngoài vùng định nghĩa JEF nên hiển thị theo quy tắc ký tự vô hiệu (`■` hoặc khoảng trắng toàn giác `4040H`).

**3. Tài liệu chính thức đối chiếu**

| Hạng mục | Nội dung quy định chính thức | Nguồn chính thức |
|---|---|---|
| Phiên bản & cấu trúc WSMGR V9.3.0 | Tài liệu hướng dẫn chung cho `WSMGR(32bit/64bit) V9.3.0` (`B1FW-6070-04Z2(00)`, 2022/01): mục `3.3.1` (đổi shift trong `日本語フィールド`), `A.1.2` (ký tự vô hiệu: trong JEF → `■`, ngoài JEF → `4040H`), `A.5` (JEF) | [WSMGR V9 使用手引書 (B1FW-6070-04Z2)](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/index.html) / [1.1.2 (V9.3.0)](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/b6070-01-01-01-02.html) |
| Bảng mã EBCDIC 1-byte | Quy định hex trên WSMGR V9.3.0: `A`=`C1`, `1`=`F1`, `4`=`F4`, `9`=`F9`, khoảng trắng=`40` | [WSMGR V9 使用手引書 A.4 コード変換規則](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/b6070-a-04-00.html) |
| Quy cách trường 2-byte (`K属性`) | `K属性` không gắn shift code, xử lý trên tiền đề dữ liệu 2-byte không chứa shift code; nhập khác 2-byte → cảnh báo/thay thế, sai cấu trúc → `結果は不定` | [Interstage Service Integrator V9.5.0 解説書 5.8.1](https://resources.global.fujitsu/software/manual/b1x1-0278/01z200/b0278-00-05-08-01.html) |
| Cấu trúc mã JEF | JEF biểu diễn 1 ký tự = 2 byte (dựa trên JIS 78), gắn shift code trước/sau khi trộn với EBCDIC | [Linkexpress 運用ガイド 5.3](https://resources.global.fujitsu/software/manual/j2x1-5930/11z200/unyo05/unyo0384.html) / [Interstage Charset Manager V10 C.1](https://resources.global.fujitsu/software/manual/b1wd-3570/03z200/b3570-c-01-00.html) |
| Nguyên tắc chung chuẩn COBOL | Chuẩn ngôn ngữ COBOL không quy định hành vi khi dữ liệu sai kiểu định nghĩa | [COBOLコンソーシアム (富士通執筆)](https://www.cobol.gr.jp/technical/base025/) |

---

## 日本語版

### 【調査結果】日本語項目（`PIC N`）への半角入力時における漢字表示メカニズム（富士通メインフレーム／WSMGR(64bit) V9.3.0）

**1. バイトレベルの処理フロー概要**  
**WSMGR(64bit) V9.3.0** 上で `PIC N` 項目へ半角英数字を入力してEnter押下した場合、**1バイトEBCDICバイト列がそのまま `PIC N` 領域に格納され、出力時に2バイトJEFコード（`JIS X 0208 + X'8080'`）として復号される**ことで漢字が表示される。

```text
[WSMGR: 半角入力]       [ホスト: PIC N格納]          [ホスト→WSMGR: JEF 2バイト出力]
  "AA" ──(EBCDIC)──▶  X'C1C1'（元バイト保持） ──(JEF=JIS+8080)──▶ JIS 4141 →「疏」
  "11" ──(EBCDIC)──▶  X'F1F1'（元バイト保持） ──(JEF=JIS+8080)──▶ JIS 7171 →「髑」
  "33" ──(EBCDIC)──▶  X'F3F3'（元バイト保持） ──(JEF=JIS+8080)──▶ JIS 7373 →「齠」
  "44" ──(EBCDIC)──▶  X'F4F4'（元バイト保持） ──(JIS X 0208外)──▶「■」／全角空白
  "99" ──(EBCDIC)──▶  X'F9F9'（元バイト保持） ──(標準JEF範囲外)──▶「■」／全角空白
  "A"  ──(EBCDIC)──▶  X'C140'（X'40'補完）   ──(2B目がA1-FE外)─▶「■」／全角空白
```

**2. 文字コード上のポイント**
- **WSMGR(64bit) V9.3.0側：** `日本語フィールド` でも操作により半角シフトへ切替可能であり、入力文字は1バイトの **EBCDICコード**（`A`=`C1`～`Z`=`E9`、`0`=`F0`～`9`=`F9`、空白=`40`）としてホストへ送信される。
- **ホスト側（`PIC N`／`K属性`）：** シフトコード（`0x28`/`0x29`）を含まない2バイトの **JEFコード** 格納領域として扱われ、画面出力時は領域内バイト列全体が2バイト単位のJEF文字（前後シフトコード付与）として復号される。
- **コード領域の重複（`EBCDIC` ↔ `JEF`）：**
  - JEFのJIS漢字領域（`JIS X 0208 + X'8080'`）は `B0A1`～`F4A6`（JIS第2水準終端：`F4A6`「熙」）。
  - `A`–`Z`（`C1`–`E9`）および `0`–`3`（`F0`–`F3`）がこの範囲に収まるため、2文字結合で該当漢字が表示される（`C1C1`=「疏」、`F1F1`=「髑」、`F3F3`=「齠」）。
  - `44`–`99`（`F4F4`–`F9F9`）および奇数文字（`C140`）はJEF有効範囲外となり、無効文字（`■` または全角空白 `4040H`）として処理される。

**3. 参照資料（富士通公式マニュアル・規格）**

| 確認項目 | 公式記載内容 | 参照先 |
|---|---|---|
| WSMGR V9.3.0 仕様（シフト切替・無効文字・JEF） | `WSMGR(32bit/64bit) V9.3.0` 対応版（`B1FW-6070-04Z2(00)`、2022年1月）：`3.3.1`（日本語フィールドでのシフト変更可）、`A.1.2`（無効文字：JEF内未定義 → `■`、JEF外 → 全角空白 `4040H`）、`A.5`（JEFコード） | [WSMGR V9 使用手引書 (B1FW-6070-04Z2)](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/index.html) / [1.1.2 (V9.3.0)](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/b6070-01-01-01-02.html) |
| 1バイトEBCDICコード表 | WSMGR V9.3.0 対応規則：`A`=`C1`、`1`=`F1`、`4`=`F4`、`9`=`F9`、空白=`40` | [WSMGR V9 使用手引書 A.4 コード変換規則](https://resources.global.fujitsu/software/manual/b1fw-6070/04z200/b6070-a-04-00.html) |
| 2バイト漢字項目（`K属性`） | シフトコードなし2バイト前提。2バイト以外入力時はワーニング・代替文字置換、形式不整合時は「結果は不定」 | [Interstage Service Integrator V9.5.0 解説書 5.8.1](https://resources.global.fujitsu/software/manual/b1x1-0278/01z200/b0278-00-05-08-01.html) |
| JEFコード体系 | JEFは1文字2バイト（78年JIS準拠）、EBCDIC混在時は前後にシフトコード付加 | [Linkexpress 運用ガイド 5.3](https://resources.global.fujitsu/software/manual/j2x1-5930/11z200/unyo05/unyo0384.html) / [Interstage Charset Manager V10 C.1](https://resources.global.fujitsu/software/manual/b1wd-3570/03z200/b3570-c-01-00.html) |
| COBOL言語仕様上の原則 | COBOLの言語仕様では、データ定義と矛盾する誤った使い方をした場合の動作は規定されない | [COBOLコンソーシアム（富士通執筆）](https://www.cobol.gr.jp/technical/base025/) |