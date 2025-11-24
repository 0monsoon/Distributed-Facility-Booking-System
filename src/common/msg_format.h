#ifndef MSG_FORMAT_H
#define MSG_FORMAT_H
#include <stdint.h> //for cross platform consistency
//msg type
#define MSG_REQUEST    1
#define MSG_RESPONSE   2
#define MSG_ERROR  3
//opcode
#define OP_QUERY   0x10   
#define OP_BOOK    0x11   
#define OP_CANCEL  0x12   //idempotent
#define OP_EXTEND  0x13   //unidempotent

#pragma pack(push, 1)   //for structure padding
typedef struct {          // all: 1+1+4+4+4 = 14
    uint8_t  msgtype;     // 1
    uint8_t  opcode;      // 1
    uint32_t clientid;    // 4
    uint32_t requestid;   // 4
    uint32_t payloadlength;  //4 
} MsgHeader;          //for local
#pragma pack(pop)     //renew padding

int      encodeString(char *buf, int offset, const char *str);
int      decodeString(const char *buf, int offset, char *out, int maxlen);
int      encodeUInt32(char *buf, int offset, uint32_t value);
uint32_t decodeUInt32(const char *buf, int offset);

int encodeHeader(char *buf, const MsgHeader *h);
// at least 14
int decodeHeader(const char *buf, int buflen, MsgHeader *out);
// <14 return -1

#endif
