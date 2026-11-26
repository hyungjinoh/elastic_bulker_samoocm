package com.samoocm.service;

import com.rayful.bulk.service.BaseEtcReader;
import com.rayful.bulk.vo.CountLogVO;
import com.rayful.bulk.vo.DFLoadVO;
import com.rayful.bulk.vo.df.QueryItemVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;


/**
 * ecm_projects.xml 전용 EtcReader.
 * <p/>
 * etc_query(participants_query)로 프로젝트 참여자 목록을 조회하여,
 * 컬럼별로 "병렬 리스트(user_id_list[i] ↔ user_name_list[i] ↔ ... 는 같은 참여자)"를 구성해 dataMap에 채운다.
 * <p/>
 * 색인 일관성 보장 규칙:
 *  1) 참여자가 0명이든, 쿼리 자체가 실패하든, PARTICIPANT_FIELDS 에 정의된 ES 필드는
 *     반드시 dataMap에 키가 존재한다 (값이 없으면 null, 있으면 List).
 *  2) 한 참여자 행(row) 내에서 특정 컬럼 값이 null이어도 해당 위치에 null을 그대로 채워서
 *     리스트 길이(참여자 수)와 인덱스 정합성을 깨지 않는다.
 */
public class deptEtcReader extends BaseEtcReader {
    private static final Logger logger = LoggerFactory.getLogger(deptEtcReader.class);

    private static final String ETC_QUERY_ID = "folderPath_Query";

    public deptEtcReader(DFLoadVO dfVO, Properties prop) throws Exception {
        super(dfVO, prop);
    }

    @Override
    public void executeEtc(Map<String, Object> keyMap, Map<String, Object> dataMap, String indexMode, CountLogVO etcLogVO) {


        try {

                String folderPath = (String) dataMap.get("folderPath");
                dataMap.put("folderPath", toDisplayFolderPath(folderPath));

                String fileContent = (String) dataMap.get("fileContent");
//                fileContent="\n\n";
                dataMap.put("fileContent", cleanupFileContent(fileContent));

//부서리터 권한목록 추가
                List<String> deptLeaderStr = getDeptLeaderTags(keyMap, dataMap, dfVO, etcLogVO);
                dataMap.put("deptLeaderStr", deptLeaderStr);

                etcLogVO.increaseSuccessCount();

        } catch (Exception e) {
            logger.error("[new_projectsEtcReader] folderPath_Query 처리 실패. " , e);
            etcLogVO.increaseFailCount("folderPath_Query failed." + ", message=" + e.getMessage());
        }
    }

    // 폴더경로를 > 형식으로 구분하여 처리함
    public String toDisplayFolderPath(String folderPath) {
        if (folderPath == null || folderPath.isEmpty()) {
            return folderPath;
        }
        return folderPath.replace("/", ">");
    }

    // 폴더경로를 > 형식으로 구분하여 처리함
    public String cleanupFileContent(String fcnt) {
        if (fcnt == null || fcnt.isEmpty()) {
            return fcnt;
        }

        if(fcnt.equals("\n\n")) {
            return "";
        }
        return fcnt.replace("\\n", " ");
    }

    /**
     * 권한 - 폴더
     * [etc-단건] 부서문서 — 특정 문서 1건의 deptLeaderTags만 빠르게 계산
     * [etc] 부서문서 — "부서장/팀관리자 역할이면 ACL 지정 없이 읽을 수 있다" 규칙 전용
     * @param dfVO
     * @param keyMap
     * @return
     */
    public List<String> getDeptLeaderTags(Map<String, Object> keyMap, Map<String, Object> dataMap, DFLoadVO dfVO, CountLogVO etcLogVO) {
        String queryId = "deptReader_query";

        List<String> resultlist = new ArrayList<>();

        QueryItemVO queryItemVO = dfVO.query.getEtcQuery(queryId);
        if(queryItemVO != null) {
            try {
                List<Map<String, Object>> selectList = this.jdbcDAO.selectQueryList(dfVO, queryItemVO.getSql(), keyMap, queryItemVO.getConnectionId());

                if(selectList != null) {
                    for (Map<String, Object> map : selectList) {

//                        DEPTLEADER:jwyou1|DEPTLEADER:koodaeun|DEPTLEADER:searchTest
                        String deptLeaderTags = (String) map.get("deptLeaderTags");
                        // 1. 양끝 공백 제거(trim) 후 "|" 기준으로 분리
                        String[] splitArray = deptLeaderTags.trim().split("\\|");

                        // 2. ArrayList로 변환
                        resultlist = new ArrayList<>(Arrays.asList(splitArray));
                    }
                    //etcSuccessCnt = etcSuccessCnt + 1;
                    etcLogVO.increaseSuccessCount();
                }

            } catch (Exception e) {
                //etcFailCnt = etcFailCnt + 1;
                etcLogVO.increaseFailCount(e.toString());
            }

        } else {
            //etcFailCnt = etcFailCnt + 1;
            etcLogVO.increaseFailCount("EtcQuery not found [" + queryId + "]");
        }

        return resultlist;
    }
}