import{m as G,o as h,f as x,A as Z,w as _,h as d,s as l,D as n,q as c,E as H,l as ee,O as te,a as z,e as A,U as F}from"./vendor-DN-FZYwn.js";import{B as ae,J as oe,f as ne,L as Q,A as f,u as re,v as y,M as ie,b as se}from"./index-DLot1Ok7.js";import{s as j}from"./index-CdEQH8FR.js";import{s as p}from"./index-FbWRVI7P.js";var le=`
    .p-textarea {
        font-family: inherit;
        font-feature-settings: inherit;
        font-size: 1rem;
        color: dt('textarea.color');
        background: dt('textarea.background');
        padding-block: dt('textarea.padding.y');
        padding-inline: dt('textarea.padding.x');
        border: 1px solid dt('textarea.border.color');
        transition:
            background dt('textarea.transition.duration'),
            color dt('textarea.transition.duration'),
            border-color dt('textarea.transition.duration'),
            outline-color dt('textarea.transition.duration'),
            box-shadow dt('textarea.transition.duration');
        appearance: none;
        border-radius: dt('textarea.border.radius');
        outline-color: transparent;
        box-shadow: dt('textarea.shadow');
    }

    .p-textarea:enabled:hover {
        border-color: dt('textarea.hover.border.color');
    }

    .p-textarea:enabled:focus {
        border-color: dt('textarea.focus.border.color');
        box-shadow: dt('textarea.focus.ring.shadow');
        outline: dt('textarea.focus.ring.width') dt('textarea.focus.ring.style') dt('textarea.focus.ring.color');
        outline-offset: dt('textarea.focus.ring.offset');
    }

    .p-textarea.p-invalid {
        border-color: dt('textarea.invalid.border.color');
    }

    .p-textarea.p-variant-filled {
        background: dt('textarea.filled.background');
    }

    .p-textarea.p-variant-filled:enabled:hover {
        background: dt('textarea.filled.hover.background');
    }

    .p-textarea.p-variant-filled:enabled:focus {
        background: dt('textarea.filled.focus.background');
    }

    .p-textarea:disabled {
        opacity: 1;
        background: dt('textarea.disabled.background');
        color: dt('textarea.disabled.color');
    }

    .p-textarea::placeholder {
        color: dt('textarea.placeholder.color');
    }

    .p-textarea.p-invalid::placeholder {
        color: dt('textarea.invalid.placeholder.color');
    }

    .p-textarea-fluid {
        width: 100%;
    }

    .p-textarea-resizable {
        overflow: hidden;
        resize: none;
    }

    .p-textarea-sm {
        font-size: dt('textarea.sm.font.size');
        padding-block: dt('textarea.sm.padding.y');
        padding-inline: dt('textarea.sm.padding.x');
    }

    .p-textarea-lg {
        font-size: dt('textarea.lg.font.size');
        padding-block: dt('textarea.lg.padding.y');
        padding-inline: dt('textarea.lg.padding.x');
    }
`,de={root:function(a){var u=a.instance,s=a.props;return["p-textarea p-component",{"p-filled":u.$filled,"p-textarea-resizable ":s.autoResize,"p-textarea-sm p-inputfield-sm":s.size==="small","p-textarea-lg p-inputfield-lg":s.size==="large","p-invalid":u.$invalid,"p-variant-filled":u.$variant==="filled","p-textarea-fluid":u.$fluid}]}},ue=ae.extend({name:"textarea",style:le,classes:de}),ce={name:"BaseTextarea",extends:oe,props:{autoResize:Boolean},style:ue,provide:function(){return{$pcTextarea:this,$parentInstance:this}}};function w(e){"@babel/helpers - typeof";return w=typeof Symbol=="function"&&typeof Symbol.iterator=="symbol"?function(a){return typeof a}:function(a){return a&&typeof Symbol=="function"&&a.constructor===Symbol&&a!==Symbol.prototype?"symbol":typeof a},w(e)}function pe(e,a,u){return(a=me(a))in e?Object.defineProperty(e,a,{value:u,enumerable:!0,configurable:!0,writable:!0}):e[a]=u,e}function me(e){var a=fe(e,"string");return w(a)=="symbol"?a:a+""}function fe(e,a){if(w(e)!="object"||!e)return e;var u=e[Symbol.toPrimitive];if(u!==void 0){var s=u.call(e,a);if(w(s)!="object")return s;throw new TypeError("@@toPrimitive must return a primitive value.")}return(a==="string"?String:Number)(e)}var k={name:"Textarea",extends:ce,inheritAttrs:!1,observer:null,mounted:function(){var a=this;this.autoResize&&(this.observer=new ResizeObserver(function(){requestAnimationFrame(function(){a.resize()})}),this.observer.observe(this.$el))},updated:function(){this.autoResize&&this.resize()},beforeUnmount:function(){this.observer&&this.observer.disconnect()},methods:{resize:function(){if(this.$el.offsetParent){var a=this.$el.style.height,u=parseInt(a)||0,s=this.$el.scrollHeight,S=!u||s>u,m=u&&s<u;m?(this.$el.style.height="auto",this.$el.style.height="".concat(this.$el.scrollHeight,"px")):S&&(this.$el.style.height="".concat(s,"px"))}},onInput:function(a){this.autoResize&&this.resize(),this.writeValue(a.target.value,a)}},computed:{attrs:function(){return G(this.ptmi("root",{context:{filled:this.$filled,disabled:this.disabled}}),this.formField)},dataP:function(){return ne(pe({invalid:this.$invalid,fluid:this.$fluid,filled:this.$variant==="filled"},this.size,this.size))}}},ve=["value","name","disabled","aria-invalid","data-p"];function be(e,a,u,s,S,m){return h(),x("textarea",G({class:e.cx("root"),value:e.d_value,name:e.name,disabled:e.disabled,"aria-invalid":e.invalid||void 0,"data-p":m.dataP,onInput:a[0]||(a[0]=function(){return m.onInput&&m.onInput.apply(m,arguments)})},m.attrs),null,16,ve)}k.render=be;const ye=[{num:0,name:"Extract"},{num:1,name:"Query"},{num:2,name:"API"},{num:3,name:"Data Assurance"},{num:4,name:"Distribution"},{num:5,name:"Query - view down to practice level"},{num:6,name:"Query - view down to CCG/Borough level"},{num:7,name:"Query - view down to STP level"}],je=[{num:0,name:"Active"},{num:1,name:"Inactive"}],ge=[{num:0,name:"Explicit Consent"},{num:1,name:"Implied Consent"}],he=[{num:0,name:"Submitted"},{num:1,name:"Approved"}],xe=[{num:0,name:"Audit only"},{num:1,name:"Temporary Store And Forward"},{num:2,name:"Permanent Record Store"}],we=[{num:0,name:"Patient identifiable data"},{num:1,name:"Pseudonymised data"}];function Se(e){return e===2||e===4}const Pe=["vhp_ui_admin","datasteward_admin"];function Me(){const e=Q.GetRoles();return e===null||e.some(a=>Pe.includes(a))}function Ve(e){return e?/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(e)?`${e} (legacy user id)`:e:""}async function Ie(e){return(await f.post("/project",e)).data}async function Le(e,a){return(await f.post("/project/updateMappings",{uuid:e,...a})).data}async function Re(){return(await f.get("/project")).data}async function He(e){return(await f.get("/project",{params:{uuid:e}})).data}async function Fe(e){return(await f.get("/project/publishers",{params:{uuid:e}})).data}async function Ge(e){return(await f.get("/project/subscribers",{params:{uuid:e}})).data}async function Qe(e){return(await f.get("/project/cohorts",{params:{uuid:e}})).data}async function Je(e){return(await f.get("/project/dataSets",{params:{uuid:e}})).data}async function Ke(e){return(await f.get("/project/dsas",{params:{uuid:e}})).data}async function We(e){return(await f.get("/project/documents",{params:{uuid:e}})).data}const De={class:"project-editor"},$e={class:"row"},Ce={class:"row"},ze={class:"row"},Ae={class:"row"},ke={key:0,class:"row",style:{"align-items":"center"}},Ne={key:0,style:{display:"flex","align-items":"center",gap:"6px","white-space":"nowrap"}},Te={key:1,class:"row"},Ue=Z({__name:"ProjectEditor",props:{editable:{type:Boolean,default:!0},project:{default:null}},emits:["projectSaved"],setup(e,{expose:a,emit:u}){const s=e,S=u,m=re(),P=A(!1),g=A(!1),o=A({});function D(){var i,t;o.value=s.project?{...s.project}:{name:"",projectStatusId:0,storageProtocolId:0},g.value=!!((i=s.project)!=null&&i.authorisedBy&&((t=s.project)!=null&&t.authorisedDate)),P.value=!1}D(),_(()=>s.project,D);const N=F(()=>Se(o.value.projectTypeId)),T=F(()=>!!o.value.startDate&&!!o.value.endDate&&o.value.endDate<o.value.startDate);function J(){o.value.configName&&(o.value.configName=o.value.configName.replace(/\s/g,"_"))}function K(i){if(!i)return"";const t=new Date(i);return isNaN(t.getTime())?i:t.toLocaleString("en-GB")}function $(i){const t=i==null?void 0:i.trim();return t||void 0}function W(i){var v,b;const t=(v=i==null?void 0:i.response)==null?void 0:v.data;return((b=i==null?void 0:i.response)==null?void 0:b.status)===403?"Only DataSteward admins can edit projects.":typeof t=="string"&&t?t:"The project could not be saved."}async function X(){var v,b,r,V,U,B,E,O,q,M,L,R;P.value=!0;const i=o.value;if(!((v=i.name)!=null&&v.trim())||i.projectStatusId==null)return m.add({severity:"error",summary:"Please enter the required fields marked by *",life:4e3}),!1;if(T.value)return m.add({severity:"error",summary:"End date must come after start date",life:4e3}),!1;const t={uuid:(b=s.project)==null?void 0:b.uuid,name:i.name.trim(),leadUser:(r=s.project)==null?void 0:r.leadUser,technicalLeadUser:(V=s.project)==null?void 0:V.technicalLeadUser,consentModelId:i.consentModelId??void 0,deidentificationLevel:i.deidentificationLevel??void 0,projectTypeId:i.projectTypeId??void 0,securityInfrastructureId:(U=s.project)==null?void 0:U.securityInfrastructureId,ipAddress:(B=s.project)==null?void 0:B.ipAddress,summary:$(i.summary),businessCase:(E=s.project)==null?void 0:E.businessCase,businessCaseStatus:i.businessCaseStatus??void 0,objectives:$(i.objectives),securityArchitectureId:(O=s.project)==null?void 0:O.securityArchitectureId,storageProtocolId:i.storageProtocolId??void 0,flowScheduleId:(q=s.project)==null?void 0:q.flowScheduleId,projectStatusId:i.projectStatusId,startDate:i.startDate||void 0,endDate:i.endDate||void 0,configName:$(i.configName),authorisedBy:g.value?((M=s.project)==null?void 0:M.authorisedBy)||Q.GetUserName()||"current-user":void 0,authorisedDate:g.value?((L=s.project)==null?void 0:L.authorisedDate)||new Date().toISOString().slice(0,19):void 0};try{const I=await Ie(t),C=!((R=s.project)!=null&&R.uuid);return m.add({severity:"success",summary:C?"Project created":"Project saved",life:3e3}),S("projectSaved",C?I:s.project.uuid,C),!0}catch(I){return console.error("Failed to save project",I),m.add({severity:"error",summary:W(I),life:5e3}),!1}}function Y(){D()}return a({saveProject:X,cancelEdits:Y}),(i,t)=>{var v,b;return h(),x("div",De,[d("div",$e,[l(n(p),{class:"half"},{default:c(()=>{var r;return[l(n(y),{id:"projectName",modelValue:o.value.name,"onUpdate:modelValue":t[0]||(t[0]=V=>o.value.name=V),disabled:!e.editable,invalid:e.editable&&P.value&&!((r=o.value.name)!=null&&r.trim()),maxlength:"100",style:{width:"100%"}},null,8,["modelValue","disabled","invalid"]),t[13]||(t[13]=d("label",{for:"projectName"},[H("Name "),d("span",{style:{color:"red"}},"*")],-1))]}),_:1}),l(n(p),{class:"half"},{default:c(()=>[l(n(j),{id:"projectBusinessCase",modelValue:o.value.businessCaseStatus,"onUpdate:modelValue":t[1]||(t[1]=r=>o.value.businessCaseStatus=r),options:n(he),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"]),t[14]||(t[14]=d("label",{for:"projectBusinessCase"},"Business case",-1))]),_:1})]),d("div",Ce,[l(n(p),{class:"half"},{default:c(()=>[l(n(k),{id:"projectSummary",modelValue:o.value.summary,"onUpdate:modelValue":t[2]||(t[2]=r=>o.value.summary=r),rows:"4",maxlength:"500",disabled:!e.editable,style:{width:"100%",resize:"none"}},null,8,["modelValue","disabled"]),t[15]||(t[15]=d("label",{for:"projectSummary"},"Summary",-1))]),_:1}),l(n(p),{class:"half"},{default:c(()=>[l(n(k),{id:"projectObjectives",modelValue:o.value.objectives,"onUpdate:modelValue":t[3]||(t[3]=r=>o.value.objectives=r),rows:"4",maxlength:"500",disabled:!e.editable,style:{width:"100%",resize:"none"}},null,8,["modelValue","disabled"]),t[16]||(t[16]=d("label",{for:"projectObjectives"},"Objectives",-1))]),_:1})]),d("div",ze,[l(n(p),{class:"quarter"},{default:c(()=>[l(n(j),{id:"projectStorageProtocol",modelValue:o.value.storageProtocolId,"onUpdate:modelValue":t[4]||(t[4]=r=>o.value.storageProtocolId=r),options:n(xe),"option-value":"num","option-label":"name",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"]),t[17]||(t[17]=d("label",{for:"projectStorageProtocol"},"Storage protocol",-1))]),_:1}),l(n(p),{class:"quarter"},{default:c(()=>[l(n(j),{id:"projectConsentModel",modelValue:o.value.consentModelId,"onUpdate:modelValue":t[5]||(t[5]=r=>o.value.consentModelId=r),options:n(ge),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"]),t[18]||(t[18]=d("label",{for:"projectConsentModel"},"Patient consent model",-1))]),_:1}),l(n(p),{class:"quarter"},{default:c(()=>[l(n(j),{id:"projectDeidentification",modelValue:o.value.deidentificationLevel,"onUpdate:modelValue":t[6]||(t[6]=r=>o.value.deidentificationLevel=r),options:n(we),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"]),t[19]||(t[19]=d("label",{for:"projectDeidentification"},"De-identification level",-1))]),_:1}),l(n(p),{class:"quarter"},{default:c(()=>[l(n(j),{id:"projectType",modelValue:o.value.projectTypeId,"onUpdate:modelValue":t[7]||(t[7]=r=>o.value.projectTypeId=r),options:n(ye),"option-value":"num","option-label":"name","show-clear":"",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","options","disabled"]),t[20]||(t[20]=d("label",{for:"projectType"},"Project type",-1))]),_:1})]),d("div",Ae,[l(n(p),{class:"quarter"},{default:c(()=>[l(n(j),{id:"projectStatus",modelValue:o.value.projectStatusId,"onUpdate:modelValue":t[8]||(t[8]=r=>o.value.projectStatusId=r),options:n(je),"option-value":"num","option-label":"name",disabled:!e.editable,invalid:e.editable&&P.value&&o.value.projectStatusId==null,style:{width:"100%"}},null,8,["modelValue","options","disabled","invalid"]),t[21]||(t[21]=d("label",{for:"projectStatus"},[H("Status "),d("span",{style:{color:"red"}},"*")],-1))]),_:1}),l(n(p),{class:"quarter"},{default:c(()=>[l(n(y),{id:"projectStartDate",modelValue:o.value.startDate,"onUpdate:modelValue":t[9]||(t[9]=r=>o.value.startDate=r),type:"date",disabled:!e.editable,style:{width:"100%"}},null,8,["modelValue","disabled"]),t[22]||(t[22]=d("label",{for:"projectStartDate"},"Start date",-1))]),_:1}),l(n(p),{class:"quarter"},{default:c(()=>[l(n(y),{id:"projectEndDate",modelValue:o.value.endDate,"onUpdate:modelValue":t[10]||(t[10]=r=>o.value.endDate=r),type:"date",disabled:!e.editable,invalid:T.value,style:{width:"100%"}},null,8,["modelValue","disabled","invalid"]),t[23]||(t[23]=d("label",{for:"projectEndDate"},"End date",-1))]),_:1}),t[24]||(t[24]=d("div",{class:"quarter"},null,-1))]),N.value||e.editable?(h(),x("div",ke,[ee(l(n(p),{style:{flex:"1 1 auto"}},{default:c(()=>[l(n(y),{id:"projectConfigName",modelValue:o.value.configName,"onUpdate:modelValue":t[11]||(t[11]=r=>o.value.configName=r),maxlength:"200",disabled:!e.editable,style:{width:"100%"},onInput:J},null,8,["modelValue","disabled"]),t[25]||(t[25]=d("label",{for:"projectConfigName"},"Config name",-1))]),_:1},512),[[te,N.value]]),e.editable?(h(),x("div",Ne,[l(n(ie),{modelValue:g.value,"onUpdate:modelValue":t[12]||(t[12]=r=>g.value=r),"input-id":"projectAuthorised",binary:!0},null,8,["modelValue"]),t[26]||(t[26]=d("label",{for:"projectAuthorised"},"authorised?",-1))])):z("",!0)])):z("",!0),(v=e.project)!=null&&v.authorisedBy||(b=e.project)!=null&&b.authorisedDate?(h(),x("div",Te,[l(n(p),{class:"half"},{default:c(()=>{var r;return[l(n(y),{id:"projectAuthorisedBy","model-value":n(Ve)((r=e.project)==null?void 0:r.authorisedBy),disabled:"",style:{width:"100%"}},null,8,["model-value"]),t[27]||(t[27]=d("label",{for:"projectAuthorisedBy"},"Authorised by",-1))]}),_:1}),l(n(p),{class:"half"},{default:c(()=>{var r;return[l(n(y),{id:"projectAuthorisedDate","model-value":K((r=e.project)==null?void 0:r.authorisedDate),disabled:"",style:{width:"100%"}},null,8,["model-value"]),t[28]||(t[28]=d("label",{for:"projectAuthorisedDate"},"Date authorised",-1))]}),_:1})])):z("",!0)])}}}),Xe=se(Ue,[["__scopeId","data-v-266aecaf"]]);export{Xe as P,He as a,Ke as b,Me as c,Fe as d,Ge as e,We as f,Re as g,Qe as h,Je as i,Le as u};
