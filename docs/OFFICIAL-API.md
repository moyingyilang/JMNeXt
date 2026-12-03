# 官方 App 接口清单（从官方源码提取）

**来源**：`/root/projects/jmc/JMComic_SRC/static/js/`（官方 2.1.9 的 Cordova web 资源，含完整 TypeScript 源码，不是压缩后的 bundle）。
接口常量定义在 `apiPaths.ts`，调用参数与响应处理在各 `*Action.ts`。

比拆 APK 省事：官方前端代码就是明文，`jadx`/`apktool` 反而只能看到打包后的 JS。

## 一、收藏与历史：实测 + 源码双向确认

### 收藏

| 项 | 事实 |
| --- | --- |
| 列表 | `GET favorite`，参数 `{ page, folder_id, o }`；`o` 是排序（默认 `mr`） |
| 响应 | `{ list: [...], folder_list: [...], total: "字符串", count: 数字 }` |
| 条目字段 | `id / author / description / name / latest_ep / latest_ep_aid / image / category / category_sub` |
| 条目里的时间 | **没有** |
| 条目里的 folder_id | **没有** —— 归属只能靠「按 folder_id 查询」判断 |
| 收藏夹 | `folder_list: [{ FID, UID, name }]`，**只有一层**，无父级、无顺序、无计数 |
| 添加/取消 | `POST favorite { aid }` —— 是**翻转**语义，不是幂等 add |
| 文件夹编辑 | `POST favorite_folder { type, folder_id?, folder_name?, aid? }`，type = add / edit / move / del |
| 分页终止 | `count < 20` 或累计 ≥ `total`；**页号越界会重复最后一页**，不能用「空数组」判断结束 |

### 历史

| 项 | 事实 |
| --- | --- |
| 列表 | `GET watch_list`，参数 `{ page }` |
| 响应 | `{ list: [...], total: "字符串" }` |
| 条目字段 | `id / author / description / name / image / category / category_sub` |
| 时间 / 章节 / 页码 | **全都没有** —— 服务端只记"看过哪些作品" |
| 删除一条 | `POST watch_list { id }`（注意：这个 POST 是**删除**，不是记录观看） |
| 分页 | 实测 page 1–10 返回**完全相同**的数据；page 5 偶发 HTTP 500 |

**结论**：历史与收藏都拿不到可信时间，客户端必须本地记时间；历史同步只能当一次性快照（整批沉底），不能按时间增量合并。

## 二、全部接口

| 常量 | 路径 | 方法 | 用途 | 调用处 |
| --- | --- | --- | --- | --- |
| `API_APP_SETTING` | `setting` | GET / POST | 取得 APP 設定 | settingAction.ts |
| `API_ADVERTISE_ALL` | `ad_content_all` | GET | 取得全部廣告內容 | mainAction.ts |
| `API_ADVERTISE_CONTENT_COVER` | `advertise_all` | POST | 取得封面廣告內容 | mainAction.ts |
| `API_NOVEL_LIST` | `novels` | GET | 小說列表 | novelAction.ts |
| `API_NOVEL_DETAIL` | `novel` | GET | 小說詳情 | novelAction.ts |
| `API_NOVEL_CHAPTERS` | `novelchapters` | GET | 小說章節列表 | novelAction.ts |
| `API_NOVEL_SEARCH` | `search_novels` | GET | 搜尋小說 | novelAction.ts |
| `API_NOVEL_LIKE` | `like` | POST | 小說按讚 | novelAction.ts |
| `API_NOVEL_COMMENT` | `comment` | POST | 小說留言 | novelAction.ts |
| `API_NOVEL_FAVORITES` | `novel_favorites` | POST | 小說收藏列表 | novelAction.ts |
| `API_EDIT_NOVEL_FAVORITES` | `novel_favorites_folder` | POST | 編輯小說收藏資料夾 | novelAction.ts |
| `API_NOVEL_COIN_BUY` | `coin_buy_nc` | POST | 購買小說章節 | novelAction.ts |
| `API_COMIC_SEARCH` | `search` | GET | 搜尋漫畫 | searchAction.ts |
| `API_COMIC_HOT_TAGS` | `hot_tags` | GET | 熱門標籤 | searchAction.ts |
| `API_COMIC_RANDOM_RECOMMEND` | `random_recommend` | GET | 隨機推薦 | searchAction.ts |
| `API_COMIC_PROMOTE` | `promote` | GET | 首頁主推薦列表 | mainAction.ts |
| `API_COMIC_LATEST` | `latest` | GET | 首頁最新漫畫列表 | mainAction.ts |
| `API_COMIC_PROMOTE_LIST` | `promote_list` | GET | 首頁推薦分類更多列表 | mainAction.ts |
| `API_COMIC_SER_MORE_LIST` | `serialization` | GET | 首頁連載更多列表 | mainAction.ts |
| `API_COMIC_CHAPTER` | `chapter` | — | 漫畫章節列表 | — |
| `API_COMIC_DETAIL` | `album` | GET | 漫畫詳情 | detailAction.ts |
| `API_COMIC_READ` | `comic_read` | GET | 漫畫閱讀內容 | detailAction.ts |
| `API_MEMBER_LOGIN` | `login` | POST | 會員登入 | memberAction.ts |
| `API_MEMBER_LOOUT` | `logout` | POST | 會員登出 | memberAction.ts |
| `API_MEMBER_REGISTER` | `register` | POST | 會員註冊 | memberAction.ts |
| `API_MEMBER_FORGOT` | `forgot` | POST | 忘記密碼 | memberAction.ts |
| `API_CATEGORIES_LIST` | `categories` | GET | 分類列表 | categoriesAction.ts |
| `API_CATEGORIES_FILTER_LIST` | `categories/filter` | GET | 分類篩選列表 | categoriesAction.ts |
| `API_FORUM_LIST` | `forum` | GET | 論壇列表 | forumAction.ts |
| `API_COMMENT_SEND` | `comment` | POST | 送出留言 | forumAction.ts |
| `API_COMMENT_VOTE` | `comment_vote` | — | 留言投票 | — |
| `API_COMMENT_DETELE` | `comment_delete` | POST | 刪除留言 | forumAction.ts |
| `API_CHECK_RECOMMEND_BN` | `check_recommend_book` | POST | 檢查推薦書籍 | forumAction.ts |
| `API_FAVORITE_LIST` | `favorite` | GET / POST | 收藏列表 | memberAction.ts |
| `API_LIKE_DATA` | `like` | POST | 按讚資料 | memberAction.ts |
| `API_HISTORY_LIST` | `watch_list` | POST | 觀看歷史列表 | memberAction.ts |
| `API_GAMES_LIST` | `allgames` | GET | 遊戲列表 | gamesAction.ts |
| `API_VIDEOS_LIST` | `videos` | GET | 影片列表 | moviesAction.ts |
| `API_LATEST_HANIME` | `latest_hanime` | GET | 最新動畫列表 | moviesAction.ts |
| `API_VIDEO_INFO` | `video` | GET | 影片詳情 | moviesPlayerAction.ts |
| `API_BAITU_CREATE_TOKEN` | `baitu-create-token` | GET | 建立播放 token | moviesAction.ts |
| `API_BLOGS_LIST` | `blogs` | GET | 部落格文章列表 | blogsAction.ts |
| `API_BLOG_INFO` | `blog` | GET | 部落格文章詳情 | blogsAction.ts |
| `API_GAME_INFO` | `game` | GET | 遊戲詳情 | blogsAction.ts |
| `API_FAVORITE_FOLDER` | `favorite_folder` | POST | 收藏資料夾編輯 | memberAction.ts |
| `API_TASKS_LIST` | `tasks` | POST | 任務列表 | memberAction.ts |
| `API_TASKS_BUY_LIST` | `coin` | POST | 任務金幣購買列表 | memberAction.ts |
| `API_ERROR_LOG` | `error_log` | — | 上報錯誤紀錄 | — |
| `API_WEEK` | `week` | GET | 每週必看列表 | weekAction.ts |
| `API_WEEK__FILTER_LIST` | `week/filter` | GET | 每週必看篩選列表 | weekAction.ts |
| `API_ALBUM_DOWNLOAD` | `album_download_2` | GET | 漫畫下載 | detailAction.ts |
| `API_USEREDIT` | `useredit` | POST | 使用者資料編輯 | memberAction.ts |
| `API_ADVERTISE` | `advertise` | GET | 廣告 banner | gamesAction.ts, moviesAction.ts |
| `API_ADVERTISE_CONTENT` | `ad_content` | — | 廣告內容 | — |
| `API_DAILY` | `daily` | POST | 每日簽到 | memberAction.ts |
| `API_DAILY_CHECK` | `daily_chk` | POST | 每日簽到打卡 | memberAction.ts |
| `API_DAILY_LIST` | `daily_list` | POST | 簽到列表 | memberAction.ts |
| `API_DAILY_LIST_FILTER` | `daily_list/filter` | POST | 簽到篩選列表 | memberAction.ts |
| `API_TAGS_FAVORITE` | `tags_favorite` | POST | 標籤收藏列表 | memberAction.ts |
| `API_TAGS_FAVORITE_UPDATE` | `tags_favorite_update` | POST | 更新標籤收藏 | memberAction.ts |
| `API_COIN_BUY_COMICS` | `coin_buy_comics` | POST | 金幣購買漫畫 | mainAction.ts |
| `API_COIN_BUY_CHARGE` | `coin_buy_charge` | POST | 金幣儲值 | memberAction.ts |
| `API_AD_FREE` | `ad_free` | POST | 去廣告設定 | memberAction.ts |
| `API_AD_FREE_PAY` | `payment` | POST | 去廣告付款 | memberAction.ts |
| `API_NOTIFICATIONS` | `notifications` | POST | 通知列表 | memberAction.ts |
| `API_NOTIFICATIONS_UNREAD` | `notifications/unreadCount` | POST | 未讀通知數量 | memberAction.ts |
| `API_NOTIFICATIONS_SERTRACK` | `album_sertracking` | GET / POST | 連載追蹤設定 | memberAction.ts |
| `API_NOTIFICATIONS_TRACK_LIST` | `album_tracking` | POST | 追蹤列表 | memberAction.ts |
| `API_CREATOR_AUTHOR` | `creator_author` | GET | 作者列表 | creatorAction.ts |
| `API_CREATOR_WORK` | `creator_work` | GET | 作品列表 | creatorAction.ts |
| `API_CREATOR_WORK_DETAIL` | `creator_author_work` | GET | 作者作品詳情 | creatorAction.ts |
| `API_CREATOR_WORK_INFO` | `creator_work_info` | GET | 作品資訊 | creatorAction.ts |
| `API_CREATOR_WORK_INFO_DETAIL` | `creator_work_info_detail` | GET | 作品資訊詳情 | creatorAction.ts |
| `API_SUPPORT_REPORT` | `support_report` | ? / GET / POST | 客服回報 | contactAction.ts |
| `API_TAG_BLOCK_SETTING` | `tag_block` | POST | 標籤隱藏設定 | memberAction.ts |

## 三、使用时要注意的坑

1. **`favorite` 的 POST 是翻转**：同一请求连发两次等于加了又取消。客户端必须校验返回的 `type`（官方 2.1.12 的做法是发现不一致再翻回来）。
2. **`watch_list` 的 GET/POST 语义不同**：GET 列表，POST 删一条。
3. **`like` 同时用于漫画与小说**，靠 `like_type` 区分。
4. **`categories/filter`、`week/filter`、`daily_list/filter`** 是"在某个刊期/分类下再筛"，参数里的 id 必须取自对应的列表接口，不能自己编。
5. **`setting` 用 GET 取、POST 存**，别把用户设置写死进代码（`main_web_host` 这类要跟着它走）。
6. 所有请求都带 `Token` / `Tokenparam` 头（客户端已有实现），不要绕过。
