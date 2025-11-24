#include "msg_format.h"
#include <string.h>     // memcpy / strlen
#include <winsock2.h>   // htons/htonl/ntohs/ntohl（只用字节序转换，无需 WSAStartup）


int encodeString(char *buf, int offset, const char *str) {
    uint16_t len  = (uint16_t)strlen(str);      // 2B for length
    uint16_t nlen = htons(len);                 // big endian
    memcpy(buf + offset, &nlen, 2);         // length
    memcpy(buf + offset + 2, str, len);       // message
    return offset + 2 + len;                    // new offset
}

int decodeString(const char *buf, int offset, char *out, int maxlen) {
    uint16_t nlen;                               // net length
    memcpy(&nlen, buf + offset, 2);              // read 2B
    uint16_t len = ntohs(nlen);                  // to host
    if (len >= maxlen) len = maxlen - 1;         // overflow protect
    memcpy(out, buf + offset + 2, len);          
    out[len] = '\0';                             
    return offset + 2 + len;                     
}

int encodeUInt32(char *buf, int offset, uint32_t value) {
    uint32_t nval = htonl(value);   
    memcpy(buf + offset, &nval, 4);    // write 4B
    return offset + 4; 
}

uint32_t decodeUInt32(const char *buf, int offset) {
    uint32_t nval;// receive net
    memcpy(&nval, buf + offset, 4);// read 4B
    return ntohl(nval);  // to host order
}

// [0] msgtype(1) [1] opcode(1) [2--5] clientid(4) [6--9] requestid(4) [10--13] payloadlength(4)
int encodeHeader(char *buf, const MsgHeader *h) {
    buf[0] = h->msgtype;                         // 1B
    buf[1] = h->opcode;                          // 1B

    uint32_t n_clientid = htonl(h->clientid);         // 4B clientid 
    memcpy(buf + 2, &n_clientid, 4);

    uint32_t n_requestid = htonl(h->requestid);        // 4B requestid 
    memcpy(buf + 6, &n_requestid, 4);

    uint32_t n_payloadlength = htonl(h->payloadlength);    // 4B payloadlength
    memcpy(buf + 10, &n_payloadlength, 4);

    return 14;                          
}

int decodeHeader(const char *buf, int buflen, MsgHeader *out) {
    if (buflen < 14) return -1;                 

    out->msgtype = (uint8_t)buf[0];              // 1B
    out->opcode  = (uint8_t)buf[1];              // 1B

    uint32_t n_clientid;  
    memcpy(&n_clientid, buf + 2, 4);
    out->clientid = ntohl(n_clientid);                // 4B

    uint32_t n_requestid;   
    memcpy(&n_requestid, buf + 6, 4);
    out->requestid = ntohl(n_requestid);               // 4B

    uint32_t n_payloadlength;   
    memcpy(&n_payloadlength, buf + 10, 4);
    out->payloadlength = ntohl(n_payloadlength);           // 4B

    return 14;                                   
}
